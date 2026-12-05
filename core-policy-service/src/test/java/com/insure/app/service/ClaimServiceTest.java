package com.insure.app.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

import com.insure.app.domain.Claim;
import com.insure.app.domain.ClaimStatus;
import com.insure.app.domain.Policy;
import com.insure.app.domain.PolicyStatus;
import com.insure.app.repository.AppUserRepository;
import com.insure.app.repository.ClaimEventRepository;
import com.insure.app.repository.ClaimRepository;
import com.insure.app.service.exception.BusinessRuleException;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ClaimServiceTest {

    private final ClaimService claimService = new ClaimService(mock(ClaimRepository.class),
            mock(ClaimEventRepository.class), mock(AppUserRepository.class), mock(PolicyService.class),
            Clock.systemDefaultZone());

    private static Claim claimUnderReview(PolicyStatus policyStatus, LocalDate from, LocalDate to, LocalDate incident) {
        Policy policy = new Policy();
        policy.setStatus(policyStatus);
        policy.setEffectiveDate(from);
        policy.setExpiryDate(to);
        Claim claim = new Claim();
        claim.setPolicy(policy);
        claim.setIncidentDate(incident);
        claim.setStatus(ClaimStatus.UNDER_REVIEW);
        return claim;
    }

    @Test
    void approveClaim_successfulWhenPolicyActiveAndIncidentWithinCoverage() {
        Claim claim = claimUnderReview(PolicyStatus.ACTIVE,
                LocalDate.of(2023, 1, 1), LocalDate.of(2024, 12, 31), LocalDate.of(2023, 6, 15));
        assertEquals(ClaimStatus.APPROVED, claimService.approveClaim(claim).getStatus());
    }

    @Test
    void approveClaim_failsWhenPolicyNotActive() {
        Claim claim = claimUnderReview(PolicyStatus.PENDING,
                LocalDate.of(2023, 1, 1), LocalDate.of(2024, 12, 31), LocalDate.of(2023, 6, 15));
        var ex = assertThrows(BusinessRuleException.class, () -> claimService.approveClaim(claim));
        assertTrue(ex.getMessage().contains("Policy must be ACTIVE"));
    }

    @Test
    void approveClaim_failsWhenIncidentOutsideCoverage() {
        Claim claim = claimUnderReview(PolicyStatus.ACTIVE,
                LocalDate.of(2023, 1, 1), LocalDate.of(2023, 12, 31), LocalDate.of(2024, 1, 10));
        var ex = assertThrows(BusinessRuleException.class, () -> claimService.approveClaim(claim));
        assertTrue(ex.getMessage().contains("Incident date falls outside policy coverage period"));
    }

    @Test
    void approveClaim_failsWhenClaimNotUnderReview() {
        Claim claim = claimUnderReview(PolicyStatus.ACTIVE,
                LocalDate.of(2023, 1, 1), LocalDate.of(2024, 12, 31), LocalDate.of(2023, 6, 15));
        claim.setStatus(ClaimStatus.FILED);
        assertThrows(BusinessRuleException.class, () -> claimService.approveClaim(claim));
    }
}
