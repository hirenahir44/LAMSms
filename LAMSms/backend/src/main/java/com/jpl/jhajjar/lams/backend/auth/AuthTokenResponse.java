package com.jpl.jhajjar.lams.backend.auth;

public record AuthTokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        AuthenticatedUser user) {
}
