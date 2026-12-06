package com.insure.app.service;

import com.insure.app.domain.Customer;
import com.insure.app.domain.KycStatus;
import com.insure.app.domain.Policy;
import com.insure.app.domain.PolicyStatus;
import com.insure.app.pricing.PremiumQuote;
import com.insure.app.pricing.PricingClient;
import com.insure.app.repository.ClaimEventRepository;
import com.insure.app.repository.PolicyRepository;
import com.insure.app.service.exception.BusinessRuleException;
import com.insure.app.service.exception.NotFoundException;
import com.insure.app.web.dto.PageResponse;
import com.insure.app.web.dto.PolicyRequest;
import com.insure.app.web.dto.PolicyResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Policy lifecycle: PENDING -> ACTIVE -> (CANCELLED | EXPIRED), plus renewal,
 * which issues a new PENDING policy that starts the day after the old one ends.
 */
@Service
@Transactional
public class PolicyService {

    private static final Logger log = LoggerFactory.getLogger(PolicyService.class);

    private final PolicyRepository policies;
    private final CustomerService customerService;
    private final PricingClient pricing;
    private final ClaimEventRepository claimEvents;
    private final Clock clock;

    public PolicyService(PolicyRepository policies, CustomerService customerService, PricingClient pricing,
                         ClaimEventRepository claimEvents, Clock clock) {
        this.policies = policies;
        this.customerService = customerService;
        this.pricing = pricing;
        this.claimEvents = claimEvents;
        this.clock = clock;
    }

    public PolicyResponse create(PolicyRequest request) {
        if (!request.expiryDate().isAfter(request.effectiveDate())) {
            throw new BusinessRuleException("Expiry date must be after the effective date");
        }
        Customer customer = customerService.find(request.customerId());
        if (customer.getKycStatus() != KycStatus.VERIFIED) {
            throw new BusinessRuleException("Customer KYC must be VERIFIED before a policy can be issued");
        }
        Policy p = new Policy();
        p.setCustomer(customer);
        p.setProductCode(request.productCode());
        p.setEffectiveDate(request.effectiveDate());
        p.setExpiryDate(request.expiryDate());
        p.setCoverageAmount(request.coverageAmount());
        // An explicit premium is an underwriter override; otherwise the pricing service rates it.
        p.setPremium(request.premium() != null ? request.premium() : price(p, 0));
        p.setStatus(PolicyStatus.PENDING);
        p.setPolicyNumber(nextNumber());
        return PolicyResponse.from(policies.save(p));
    }

    @Transactional(readOnly = true)
    public PolicyResponse get(Long id) {
        return PolicyResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<PolicyResponse> search(PolicyStatus status, Long customerId, Pageable pageable) {
        return PageResponse.of(policies.search(status, customerId, pageable), PolicyResponse::from);
    }

    public PolicyResponse activate(Long id) {
        Policy p = find(id);
        requireStatus(p, PolicyStatus.PENDING, "activated");
        if (p.getPremium() == null) {
            throw new BusinessRuleException("Policy " + p.getPolicyNumber() + " has no premium yet");
        }
        if (p.getExpiryDate().isBefore(today())) {
            throw new BusinessRuleException("Policy " + p.getPolicyNumber() + " has already passed its expiry date");
        }
        p.setStatus(PolicyStatus.ACTIVE);
        return PolicyResponse.from(p);
    }

    public PolicyResponse cancel(Long id) {
        Policy p = find(id);
        if (p.getStatus() != PolicyStatus.PENDING && p.getStatus() != PolicyStatus.ACTIVE) {
            throw new BusinessRuleException("Only PENDING or ACTIVE policies can be cancelled; "
                    + p.getPolicyNumber() + " is " + p.getStatus());
        }
        p.setStatus(PolicyStatus.CANCELLED);
        return PolicyResponse.from(p);
    }

    /** Issues the next term as a new PENDING policy with the same cover and length. */
    public PolicyResponse renew(Long id) {
        Policy old = find(id);
        if (old.getStatus() != PolicyStatus.ACTIVE && old.getStatus() != PolicyStatus.EXPIRED) {
            throw new BusinessRuleException("Only ACTIVE or EXPIRED policies can be renewed; "
                    + old.getPolicyNumber() + " is " + old.getStatus());
        }
        if (policies.existsByRenewedFromId(old.getId())) {
            throw new BusinessRuleException("Policy " + old.getPolicyNumber() + " has already been renewed");
        }
        long termDays = ChronoUnit.DAYS.between(old.getEffectiveDate(), old.getExpiryDate());
        Policy next = new Policy();
        next.setCustomer(old.getCustomer());
        next.setProductCode(old.getProductCode());
        next.setEffectiveDate(old.getExpiryDate().plusDays(1));
        next.setExpiryDate(next.getEffectiveDate().plusDays(termDays));
        next.setCoverageAmount(old.getCoverageAmount());
        next.setStatus(PolicyStatus.PENDING);
        next.setRenewedFrom(old);
        // One claim-free year of no-claim discount if no claim was approved on the old term.
        boolean claimFree = !claimEvents.existsByClaimPolicyIdAndEventType(old.getId(), "APPROVED");
        next.setPremium(price(next, claimFree ? 1 : 0));
        next.setPolicyNumber(nextNumber());
        return PolicyResponse.from(policies.save(next));
    }

    /** Runs every night at 00:05 and once at start-up. */
    @Scheduled(cron = "${policy.expiry-cron:0 5 0 * * *}")
    @EventListener(ApplicationReadyEvent.class)
    public void scheduledExpiry() {
        expireOverduePolicies();
    }

    public int expireOverduePolicies() {
        int count = policies.expireOverdue(today());
        if (count > 0) {
            log.info("Marked {} overdue policies as EXPIRED", count);
        }
        return count;
    }

    private java.math.BigDecimal price(Policy p, int noClaimYears) {
        PremiumQuote q = pricing.quote(p.getProductCode(), p.getCoverageAmount(), p.getCustomer().getDateOfBirth(),
                p.getEffectiveDate(), p.getExpiryDate(), noClaimYears);
        return q.totalPremium();
    }

    Policy find(Long id) {
        return policies.findById(id).orElseThrow(() -> new NotFoundException("Policy", id));
    }

    private void requireStatus(Policy p, PolicyStatus expected, String action) {
        if (p.getStatus() != expected) {
            throw new BusinessRuleException("Policy " + p.getPolicyNumber() + " is " + p.getStatus()
                    + "; only " + expected + " policies can be " + action);
        }
    }

    private String nextNumber() {
        return String.format("POL-%d-%06d", today().getYear(), policies.nextPolicyNumber());
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
