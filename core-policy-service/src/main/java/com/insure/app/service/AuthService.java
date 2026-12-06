package com.insure.app.service;

import com.insure.app.repository.AppUserRepository;
import com.insure.app.security.JwtService;
import com.insure.app.web.dto.LoginRequest;
import com.insure.app.web.dto.LoginResponse;
import com.insure.app.web.dto.UserResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(AppUserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        var user = users.findByUsername(request.username())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));
        return new LoginResponse(jwtService.issue(user), "Bearer",
                jwtService.getExpirationMs() / 1000, UserResponse.from(user));
    }
}
