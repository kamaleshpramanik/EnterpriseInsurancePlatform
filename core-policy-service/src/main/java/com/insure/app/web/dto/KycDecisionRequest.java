package com.insure.app.web.dto;

import com.insure.app.domain.KycStatus;
import jakarta.validation.constraints.NotNull;

public record KycDecisionRequest(@NotNull KycStatus status, String notes) { }
