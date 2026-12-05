package com.insure.app.service;

import com.insure.app.domain.AppUser;
import com.insure.app.domain.Claim;
import com.insure.app.domain.ClaimEvent;
import com.insure.app.domain.ClaimStatus;
import com.insure.app.domain.Policy;
import com.insure.app.domain.PolicyStatus;
import com.insure.app.domain.Role;
import com.insure.app.repository.AppUserRepository;
import com.insure.app.repository.ClaimEventRepository;
import com.insure.app.repository.ClaimRepository;
import com.insure.app.security.CurrentUser;
import com.insure.app.service.exception.BusinessRuleException;
import com.insure.app.service.exception.NotFoundException;
import com.insure.app.web.dto.ClaimEventResponse;
import com.insure.app.web.dto.ClaimRequest;
import com.insure.app.web.dto.ClaimResponse;
import com.insure.app.web.dto.PageResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Claims workflow: FILED -> UNDER_REVIEW -> (APPROVED | REJECTED) -> CLOSED.
 * Every step is written to claim_events, so each claim has a full audit trail.
 */
@Service
@Transactional
public class ClaimService {

    private final ClaimRepository claims;
    private final ClaimEventRepository events;
    private final AppUserRepository users;
    private final PolicyService policyService;
    private final Clock clock;

    public ClaimService(ClaimRepository claims, ClaimEventRepository events, AppUserRepository users,
                        PolicyService policyService, Clock clock) {
        this.claims = claims;
        this.events = events;
        this.users = users;
        this.policyService = policyService;
        this.clock = clock;
    }

    public ClaimResponse file(ClaimRequest request, CurrentUser actor) {
        Policy policy = policyService.find(request.policyId());
        if (policy.getStatus() != PolicyStatus.ACTIVE && policy.getStatus() != PolicyStatus.EXPIRED) {
            throw new BusinessRuleException("Claims can only be filed on ACTIVE or EXPIRED policies; "
                    + policy.getPolicyNumber() + " is " + policy.getStatus());
        }
        requireWithinCoverage(policy, request.incidentDate());
        if (request.lossAmount().compareTo(policy.getCoverageAmount()) > 0) {
            throw new BusinessRuleException("Loss amount exceeds the policy's coverage of " + policy.getCoverageAmount());
        }
        Claim c = new Claim();
        c.setPolicy(policy);
        c.setIncidentDate(request.incidentDate());
        c.setLossAmount(request.lossAmount());
        c.setDescription(request.description());
        c.setStatus(ClaimStatus.FILED);
        c.setClaimNumber(String.format("CLM-%d-%06d", LocalDate.now(clock).getYear(), claims.nextClaimNumber()));
        claims.save(c);
        record(c, "FILED", actor, request.description());
        return ClaimResponse.from(c);
    }

    @Transactional(readOnly = true)
    public ClaimResponse get(Long id) {
        return ClaimResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<ClaimResponse> search(ClaimStatus status, Long policyId, Long adjusterId, Pageable pageable) {
        return PageResponse.of(claims.search(status, policyId, adjusterId, pageable), ClaimResponse::from);
    }

    @Transactional(readOnly = true)
    public List<ClaimEventResponse> history(Long id) {
        find(id);
        return events.findByClaimIdOrderByEventTsAscIdAsc(id).stream().map(ClaimEventResponse::from).toList();
    }

    /** Assigns (or re-assigns) an adjuster and moves the claim into review. */
    public ClaimResponse assign(Long id, Long adjusterId, CurrentUser actor) {
        Claim c = find(id);
        if (c.getStatus() != ClaimStatus.FILED && c.getStatus() != ClaimStatus.UNDER_REVIEW) {
            throw new BusinessRuleException("Claim " + c.getClaimNumber() + " is " + c.getStatus()
                    + "; only FILED or UNDER_REVIEW claims can be assigned");
        }
        AppUser adjuster = users.findById(adjusterId).orElseThrow(() -> new NotFoundException("User", adjusterId));
        if (adjuster.getRole() != Role.CLAIMS_ADJUSTER) {
            throw new BusinessRuleException(adjuster.getUsername() + " is not a claims adjuster");
        }
        c.setAdjuster(adjuster);
        c.setStatus(ClaimStatus.UNDER_REVIEW);
        record(c, "ASSIGNED", actor, "Assigned to " + adjuster.getFullName());
        return ClaimResponse.from(c);
    }

    /**
     * Approves a claim under review. The policy must still be ACTIVE and the
     * incident must fall inside its coverage period.
     */
    public ClaimResponse approve(Long id, String notes, CurrentUser actor) {
        Claim c = find(id);
        requireReviewer(c, actor);
        approveClaim(c);
        record(c, "APPROVED", actor, notes);
        return ClaimResponse.from(c);
    }

    public ClaimResponse reject(Long id, String notes, CurrentUser actor) {
        if (notes == null || notes.isBlank()) {
            throw new BusinessRuleException("A reason is required to reject a claim");
        }
        Claim c = find(id);
        requireReviewer(c, actor);
        requireClaimStatus(c, ClaimStatus.UNDER_REVIEW, "rejected");
        c.setStatus(ClaimStatus.REJECTED);
        record(c, "REJECTED", actor, notes);
        return ClaimResponse.from(c);
    }

    public ClaimResponse close(Long id, String notes, CurrentUser actor) {
        Claim c = find(id);
        if (c.getStatus() != ClaimStatus.APPROVED && c.getStatus() != ClaimStatus.REJECTED) {
            throw new BusinessRuleException("Only APPROVED or REJECTED claims can be closed; "
                    + c.getClaimNumber() + " is " + c.getStatus());
        }
        c.setStatus(ClaimStatus.CLOSED);
        record(c, "CLOSED", actor, notes);
        return ClaimResponse.from(c);
    }

    /** The core approval rule, kept free of persistence so it is easy to unit-test. */
    Claim approveClaim(Claim claim) {
        requireClaimStatus(claim, ClaimStatus.UNDER_REVIEW, "approved");
        Policy policy = claim.getPolicy();
        if (policy.getStatus() != PolicyStatus.ACTIVE) {
            throw new BusinessRuleException("Policy must be ACTIVE to approve claim");
        }
        requireWithinCoverage(policy, claim.getIncidentDate());
        claim.setStatus(ClaimStatus.APPROVED);
        return claim;
    }

    private static void requireWithinCoverage(Policy policy, LocalDate incidentDate) {
        if (incidentDate.isBefore(policy.getEffectiveDate()) || incidentDate.isAfter(policy.getExpiryDate())) {
            throw new BusinessRuleException("Incident date falls outside policy coverage period");
        }
    }

    private static void requireClaimStatus(Claim c, ClaimStatus expected, String action) {
        if (c.getStatus() != expected) {
            throw new BusinessRuleException("Claim " + c.getClaimNumber() + " is " + c.getStatus()
                    + "; only " + expected + " claims can be " + action);
        }
    }

    /** Only the assigned adjuster (or an admin) may decide a claim. */
    private static void requireReviewer(Claim c, CurrentUser actor) {
        if (actor.role() == Role.ADMIN) {
            return;
        }
        if (c.getAdjuster() == null || !c.getAdjuster().getId().equals(actor.id())) {
            throw new BusinessRuleException("Only the adjuster assigned to " + c.getClaimNumber() + " can decide it");
        }
    }

    private void record(Claim c, String type, CurrentUser actor, String notes) {
        events.save(new ClaimEvent(c, type, users.getReferenceById(actor.id()), notes));
    }

    private Claim find(Long id) {
        return claims.findById(id).orElseThrow(() -> new NotFoundException("Claim", id));
    }
}
