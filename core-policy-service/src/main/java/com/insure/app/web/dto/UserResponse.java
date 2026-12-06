package com.insure.app.web.dto;

import com.insure.app.domain.AppUser;
import com.insure.app.domain.Role;

public record UserResponse(Long id, String username, String fullName, Role role) {
    public static UserResponse from(AppUser u) {
        return new UserResponse(u.getId(), u.getUsername(), u.getFullName(), u.getRole());
    }
}
