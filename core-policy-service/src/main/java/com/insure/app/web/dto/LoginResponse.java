package com.insure.app.web.dto;

public record LoginResponse(String token, String tokenType, long expiresInSeconds, UserResponse user) { }
