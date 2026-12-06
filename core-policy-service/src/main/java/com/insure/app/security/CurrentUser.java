package com.insure.app.security;

import com.insure.app.domain.Role;

/** The authenticated caller, taken from the JWT. */
public record CurrentUser(Long id, String username, Role role) { }
