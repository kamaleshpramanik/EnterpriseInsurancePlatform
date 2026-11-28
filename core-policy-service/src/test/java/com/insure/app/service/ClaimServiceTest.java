package com.insure.app.service;

import com.insure.app.domain.Policy;
import com.insure.app.domain.Claim;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDate;

class ClaimServiceTest {

    private final ClaimService claimService = new ClaimService();

    @Test
    void approveClaim_successfulWhenPolicyActiveAndIncidentWithinCoverage() {
        Policy policy = new Policy();
        policy.setStatus("ACTIVE");
        policy.setEffectiveDate(LocalDate.of(2023, 1, 1));
        policy.setExpiryDate(LocalDate.of(2024, 12, 31));

        Claim claim = new Claim();
        claim.setPolicy(policy);
        claim.setIncidentDate(LocalDate.of(2023, 6, 15));

        Claim approved = claimService.approveClaim(claim);
        assertEquals("APPROVED", approved.getStatus());
    }

    @Test
    void approveClaim_failsWhenPolicyNotActive() {
        Policy policy = new Policy();
        policy.setStatus("PENDING");
        policy.setEffectiveDate(LocalDate.of(2023, 1, 1));
        policy.setExpiryDate(LocalDate.of(2024, 12, 31));

        Claim claim = new Claim();
        claim.setPolicy(policy);
        claim.setIncidentDate(LocalDate.of(2023, 6, 15));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> claimService.approveClaim(claim));
        assertTrue(ex.getMessage().contains("Policy must be ACTIVE"));
    }

    @Test
    void approveClaim_failsWhenIncidentOutsideCoverage() {
        Policy policy = new Policy();
        policy.setStatus("ACTIVE");
        policy.setEffectiveDate(LocalDate.of(2023, 1, 1));
        policy.setExpiryDate(LocalDate.of(2023, 12, 31));

        Claim claim = new Claim();
        claim.setPolicy(policy);
        claim.setIncidentDate(LocalDate.of(2024, 1, 10));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> claimService.approveClaim(claim));
        assertTrue(ex.getMessage().contains("Incident date falls outside policy coverage period"));
    }
}
