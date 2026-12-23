package com.jpl.jhajjar.lams.backend.auth;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Component;

@Component
public class JwtService {
    private final JwtEncoder encoder;
    private final long accessTokenMinutes;
    private final boolean configured;
    private final String issuer;

    public JwtService(
            JwtEncoder encoder,
            @Value("${lams.auth.jwt-secret:}") String secret,
            @Value("${lams.auth.access-token-minutes:15}") long accessTokenMinutes,
            @Value("${lams.auth.issuer:lamsms}") String issuer) {
        this.encoder = encoder;
        this.accessTokenMinutes = accessTokenMinutes;
        this.configured = secret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length >= 32;
        this.issuer = issuer;
    }

    public boolean isConfigured() {
        return configured && accessTokenMinutes > 0;
    }

    public long expiresInSeconds() {
        return accessTokenMinutes * 60;
    }

    public String issue(AuthenticatedUser user) {
        if (!isConfigured()) {
            throw new IllegalStateException("LAMS_AUTH_JWT_SECRET must contain at least 32 characters");
        }
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of("lamsms-api"))
                .subject(user.id().toString())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(expiresInSeconds()))
                .claim("email", user.email())
                .claim("first_name", user.firstName())
                .claim("last_name", user.lastName())
                .claim("roles", user.roles())
                .build();
        if (user.employeeCode() != null) {
            claims = JwtClaimsSet.from(claims)
                    .claim("employee_code", user.employeeCode())
                    .build();
        }
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    public UUID userId(String subject) {
        try {
            return UUID.fromString(subject);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("Access token has an invalid subject", exception);
        }
    }
}
