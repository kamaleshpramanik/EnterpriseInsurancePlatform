package com.insure.app.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.insure.app.domain.Customer;
import com.insure.app.domain.KycStatus;
import com.insure.app.domain.Policy;
import com.insure.app.domain.PolicyStatus;
import com.insure.app.pricing.PremiumQuote;
import com.insure.app.pricing.PricingClient;
import com.insure.app.repository.ClaimEventRepository;
import com.insure.app.repository.PolicyRepository;
import com.insure.app.service.exception.BusinessRuleException;
import com.insure.app.web.dto.PolicyRequest;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PolicyServiceTest {

    private final PolicyRepository repo = mock(PolicyRepository.class);
    private final CustomerService customers = mock(CustomerService.class);
    private final Clock clock = Clock.fixed(LocalDate.of(2026, 6, 1).atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    private final PricingClient pricing = mock(PricingClient.class);
    private final ClaimEventRepository claimEvents = mock(ClaimEventRepository.class);
    private final PolicyService service = new PolicyService(repo, customers, pricing, claimEvents, clock);
    private Customer customer;

    @BeforeEach
    void setUp() {
        customer = new Customer();
        customer.setId(1L);
        customer.setFirstName("Priya");
        customer.setLastName("Sharma");
        when(customers.find(1L)).thenReturn(customer);
        when(repo.nextPolicyNumber()).thenReturn(7L);
        when(repo.save(any(Policy.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pricing.quote(any(), any(), any(), any(), any(), anyInt()))
                .thenReturn(new PremiumQuote(new BigDecimal("10000"), new BigDecimal("1800"), new BigDecimal("11800")));
    }

    private PolicyRequest request() {
        return new PolicyRequest(1L, "AUTO", LocalDate.of(2026, 6, 1), LocalDate.of(2027, 5, 31),
                new BigDecimal("500000"), null);
    }

    @Test
    void create_requiresVerifiedKyc() {
        customer.setKycStatus(KycStatus.PENDING);
        var ex = assertThrows(BusinessRuleException.class, () -> service.create(request()));
        assertTrue(ex.getMessage().contains("KYC"));
    }

    @Test
    void create_issuesPendingPolicyWithNumber() {
        customer.setKycStatus(KycStatus.VERIFIED);
        var created = service.create(request());
        assertEquals(PolicyStatus.PENDING, created.status());
        assertEquals("POL-2026-000007", created.policyNumber());
        assertEquals(new BigDecimal("11800"), created.premium());   // priced by the pricing service
    }

    @Test
    void create_keepsExplicitPremiumWithoutCallingPricing() {
        customer.setKycStatus(KycStatus.VERIFIED);
        var r = request();
        var withPremium = new PolicyRequest(r.customerId(), r.productCode(), r.effectiveDate(), r.expiryDate(),
                r.coverageAmount(), new BigDecimal("9999"));
        assertEquals(new BigDecimal("9999"), service.create(withPremium).premium());
        verifyNoInteractions(pricing);
    }

    @Test
    void activate_requiresPremium() {
        Policy p = policy(PolicyStatus.PENDING, LocalDate.of(2026, 6, 1), LocalDate.of(2027, 5, 31));
        when(repo.findById(5L)).thenReturn(Optional.of(p));
        assertThrows(BusinessRuleException.class, () -> service.activate(5L));
        p.setPremium(new BigDecimal("100"));
        assertEquals(PolicyStatus.ACTIVE, service.activate(5L).status());
    }

    @Test
    void renew_givesNoClaimDiscountOnlyWhenNoClaimWasApproved() {
        when(repo.findById(5L)).thenReturn(Optional.of(
                policy(PolicyStatus.ACTIVE, LocalDate.of(2025, 7, 1), LocalDate.of(2026, 6, 30))));
        when(claimEvents.existsByClaimPolicyIdAndEventType(5L, "APPROVED")).thenReturn(false);
        service.renew(5L);
        verify(pricing).quote(eq("AUTO"), any(), any(), any(), any(), eq(1));

        when(claimEvents.existsByClaimPolicyIdAndEventType(5L, "APPROVED")).thenReturn(true);
        service.renew(5L);
        verify(pricing).quote(eq("AUTO"), any(), any(), any(), any(), eq(0));
    }

    @Test
    void create_rejectsExpiryBeforeEffectiveDate() {
        customer.setKycStatus(KycStatus.VERIFIED);
        var bad = new PolicyRequest(1L, "AUTO", LocalDate.of(2026, 6, 1), LocalDate.of(2026, 5, 1),
                new BigDecimal("500000"), null);
        assertThrows(BusinessRuleException.class, () -> service.create(bad));
    }

    @Test
    void renew_startsTheDayAfterExpiryWithSameTerm() {
        Policy old = policy(PolicyStatus.ACTIVE, LocalDate.of(2025, 7, 1), LocalDate.of(2026, 6, 30));
        when(repo.findById(5L)).thenReturn(Optional.of(old));
        var renewed = service.renew(5L);
        assertEquals(LocalDate.of(2026, 7, 1), renewed.effectiveDate());
        assertEquals(LocalDate.of(2027, 6, 30), renewed.expiryDate());
        assertEquals(PolicyStatus.PENDING, renewed.status());
        assertEquals(5L, renewed.renewedFromId());
    }

    @Test
    void renew_refusesCancelledPolicy() {
        when(repo.findById(5L)).thenReturn(Optional.of(
                policy(PolicyStatus.CANCELLED, LocalDate.of(2025, 7, 1), LocalDate.of(2026, 6, 30))));
        assertThrows(BusinessRuleException.class, () -> service.renew(5L));
    }

    @Test
    void cancel_refusesExpiredPolicy() {
        when(repo.findById(5L)).thenReturn(Optional.of(
                policy(PolicyStatus.EXPIRED, LocalDate.of(2024, 7, 1), LocalDate.of(2025, 6, 30))));
        assertThrows(BusinessRuleException.class, () -> service.cancel(5L));
    }

    private Policy policy(PolicyStatus status, LocalDate from, LocalDate to) {
        Policy p = new Policy();
        p.setId(5L);
        p.setPolicyNumber("POL-2025-000005");
        p.setCustomer(customer);
        p.setProductCode("AUTO");
        p.setStatus(status);
        p.setEffectiveDate(from);
        p.setExpiryDate(to);
        p.setCoverageAmount(new BigDecimal("500000"));
        return p;
    }
}
