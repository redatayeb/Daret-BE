package org.exemple.daretbe.dto.auth;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInMs,
        Long userId,
        String email,
        String fullName) {}
