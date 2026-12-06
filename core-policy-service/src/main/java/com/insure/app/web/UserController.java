package com.insure.app.web;

import com.insure.app.domain.Role;
import com.insure.app.repository.AppUserRepository;
import com.insure.app.web.dto.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
@Tag(name = "Users")
public class UserController {

    private final AppUserRepository users;

    public UserController(AppUserRepository users) {
        this.users = users;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','UNDERWRITER','CLAIMS_ADJUSTER')")
    @Operation(summary = "List users, optionally by role (e.g. CLAIMS_ADJUSTER to pick an adjuster)")
    public List<UserResponse> list(@RequestParam(required = false) Role role) {
        var list = role == null ? users.findAll() : users.findByRole(role);
        return list.stream().map(UserResponse::from).toList();
    }
}
