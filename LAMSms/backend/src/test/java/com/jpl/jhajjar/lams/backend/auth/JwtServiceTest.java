package com.jpl.jhajjar.lams.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class JwtServiceTest {
    private static final String SECRET = "a-random-test-secret-with-at-least-32-bytes";

    @Test
    void issuesJwtWithSubjectRoleAndNumericEmployeeAttribution() {
        JwtService service = service(SECRET);
        AuthenticatedUser user = new AuthenticatedUser(
                UUID.randomUUID(), "Ada", "Lovelace", "ada@example.test",
                null, 4321, List.of("ROLE_USER", "ROLE_EMPLOYEE"));

        var claims = decoder(SECRET).decode(service.issue(user));

        assertThat(claims.getSubject()).isEqualTo(user.id().toString());
        assertThat(claims.getClaims().get("employee_code")).isEqualTo(4321L);
        assertThat(claims.getClaimAsStringList("roles")).containsExactly("ROLE_USER", "ROLE_EMPLOYEE");
        assertThat(claims.getExpiresAt()).isAfter(claims.getIssuedAt());
    }

    @Test
    void rejectsTamperedJwt() {
        String jwt = service(SECRET).issue(new AuthenticatedUser(
                UUID.randomUUID(), "Ada", "Lovelace", "ada@example.test",
                null, null, List.of("ROLE_USER")));
        String tampered = jwt.substring(0, jwt.lastIndexOf('.') + 1) + "invalid-signature";

        assertThatThrownBy(() -> decoder(SECRET).decode(tampered))
                .isInstanceOf(JwtException.class);
    }

    private static JwtService service(String secret) {
        SecretKey key = key(secret);
        return new JwtService(new NimbusJwtEncoder(new ImmutableSecret<>(key)),
                secret, 15, "lamsms-test");
    }

    private static JwtDecoder decoder(String secret) {
        return NimbusJwtDecoder.withSecretKey(key(secret))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    private static SecretKey key(String secret) {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }
}
