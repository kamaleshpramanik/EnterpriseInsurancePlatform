package com.insure.app.web.dto;

import com.insure.app.domain.Claim;
import com.insure.app.domain.ClaimStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record ClaimResponse(Long id, String claimNumber, Long policyId, String policyNumber,
                            ClaimStatus status, LocalDate incidentDate, BigDecimal lossAmount,
                            String description, Long adjusterId, String adjusterName,
                            LocalDateTime createdAt) {
    public static ClaimResponse from(Claim c) {
        var a = c.getAdjuster();
        return new ClaimResponse(c.getId(), c.getClaimNumber(), c.getPolicy().getId(),
                c.getPolicy().getPolicyNumber(), c.getStatus(), c.getIncidentDate(), c.getLossAmount(),
                c.getDescription(), a == null ? null : a.getId(), a == null ? null : a.getFullName(),
                c.getCreatedAt());
    }
}
