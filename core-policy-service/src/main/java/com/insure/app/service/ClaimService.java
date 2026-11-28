package com.insure.app.service;

import com.insure.app.domain.Claim;
import com.insure.app.domain.Policy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClaimService {

    // In a real app this would be injected repository beans
    // For brevity we omit repository code – focus is on business rule

    @Transactional
    public Claim approveClaim(Claim claim) {
        Policy policy = claim.getPolicy();
        // Business invariant: claim can be approved only if policy is ACTIVE
        // and incidentDate is within effective–expiry window.
        if (!"ACTIVE".equalsIgnoreCase(policy.getStatus())) {
            throw new IllegalStateException("Policy must be ACTIVE to approve claim");
        }
        if (claim.getIncidentDate().isBefore(policy.getEffectiveDate()) ||
                claim.getIncidentDate().isAfter(policy.getExpiryDate())) {
            throw new IllegalStateException("Incident date falls outside policy coverage period");
        }
        claim.setStatus("APPROVED");
        // Persist via repository (omitted) and return
        return claim;
    }
}
