package com.insure.app.web.dto;

import jakarta.validation.constraints.Size;

/** Optional free-text reason attached to a workflow action. */
public record NotesRequest(@Size(max = 2000) String notes) { }
