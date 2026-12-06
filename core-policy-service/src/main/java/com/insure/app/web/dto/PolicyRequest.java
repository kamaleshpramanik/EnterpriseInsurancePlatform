package com.insure.app.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.LocalDate;

public record PolicyRequest(
        @NotNull Long customerId,
        @NotBlank @Pattern(regexp = "[A-Z0-9_]{2,50}", message = "must be an upper-case product code, e.g. AUTO") String productCode,
        @NotNull LocalDate effectiveDate,
        @NotNull LocalDate expiryDate,
        @NotNull @DecimalMin(value = "1000.00") @Digits(integer = 13, fraction = 2) BigDecimal coverageAmount,
        @DecimalMin(value = "0.00") @Digits(integer = 13, fraction = 2) BigDecimal premium) { }
