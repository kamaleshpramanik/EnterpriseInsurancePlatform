package com.insure.app.web.dto;

import com.insure.app.domain.Policy;
import com.insure.app.domain.PolicyStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record PolicyResponse(Long id, String policyNumber, Long customerId, String customerName,
                             String productCode, LocalDate effectiveDate, LocalDate expiryDate,
                             BigDecimal coverageAmount, BigDecimal premium, PolicyStatus status,
                             Long renewedFromId, LocalDateTime createdAt) {
    public static PolicyResponse from(Policy p) {
        var c = p.getCustomer();
        return new PolicyResponse(p.getId(), p.getPolicyNumber(), c.getId(),
                c.getFirstName() + " " + c.getLastName(), p.getProductCode(), p.getEffectiveDate(),
                p.getExpiryDate(), p.getCoverageAmount(), p.getPremium(), p.getStatus(),
                p.getRenewedFrom() == null ? null : p.getRenewedFrom().getId(), p.getCreatedAt());
    }
}
