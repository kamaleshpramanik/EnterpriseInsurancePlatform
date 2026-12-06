package com.insure.app.web;

import com.insure.app.repository.AppUserRepository;
import com.insure.app.security.CurrentUser;
import com.insure.app.service.AuthService;
import com.insure.app.web.dto.LoginRequest;
import com.insure.app.web.dto.LoginResponse;
import com.insure.app.web.dto.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@Tag(name = "Auth", description = "Log in and get a JWT")
public class AuthController {

    private final AuthService authService;
    private final AppUserRepository users;

    public AuthController(AuthService authService, AppUserRepository users) {
        this.authService = authService;
        this.users = users;
    }

    @PostMapping("/login")
    @Operation(summary = "Log in with username and password; returns a bearer token")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    @Operation(summary = "The signed-in user")
    public UserResponse me(@AuthenticationPrincipal CurrentUser user) {
        return users.findById(user.id()).map(UserResponse::from).orElseThrow();
    }
}
