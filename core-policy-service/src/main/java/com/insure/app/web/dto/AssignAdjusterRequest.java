package com.insure.app.web.dto;

import jakarta.validation.constraints.NotNull;

public record AssignAdjusterRequest(@NotNull Long adjusterId) { }
