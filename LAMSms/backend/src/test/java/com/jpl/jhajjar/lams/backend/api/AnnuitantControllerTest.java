package com.jpl.jhajjar.lams.backend.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.hamcrest.Matchers.is;

import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.datasource.url=")
@AutoConfigureMockMvc
class AnnuitantControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private JwtAuthenticationConverter jwtAuthenticationConverter;

    @Test
    void annuitantEndpointsRejectRequestsWithoutAnAuthenticatedPrincipal() throws Exception {
        mockMvc.perform(get("/api/v1/annuitants/reference/phases"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.message", is("Authentication required")));
    }

    @Test
    void annuitantEndpointsReportUnavailableDatabaseWithoutInventingFallbackData() throws Exception {
        mockMvc.perform(get("/api/v1/annuitants/reference/phases")
                        .header("Authorization", "Bearer " + token(List.of("ROLE_EMPLOYEE"), 4321)))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void createValidatesRequestBeforeAttemptingDatabaseWork() throws Exception {
        mockMvc.perform(post("/api/v1/annuitants")
                        .header("Authorization", "Bearer " + token(List.of("ROLE_EMPLOYEE"), 4321))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void bearerEmployeeCanReachEmployeeEndpointAndKeepsEmployeeCodeAsPrincipal() throws Exception {
        String bearer = token(List.of("ROLE_EMPLOYEE"), 4321);
        assertThat(jwtAuthenticationConverter.convert(jwtDecoder.decode(bearer)).getName())
                .isEqualTo("4321");
        mockMvc.perform(get("/api/v1/annuitants/reference/phases")
                        .header("Authorization", "Bearer " + bearer))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void bearerUserWithoutEmployeeLinkCannotReachEmployeeEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/annuitants/reference/phases")
                        .header("Authorization", "Bearer " + token(List.of("ROLE_USER"), null)))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyAdminCanCallEmployeeLinkEndpoint() throws Exception {
        String body = "{\"userId\":\"" + UUID.randomUUID() + "\",\"employeeCode\":4321}";

        mockMvc.perform(post("/api/v1/admin/accounts/employee-link")
                        .header("Authorization", "Bearer " + token(List.of("ROLE_USER"), null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/admin/accounts/employee-link")
                        .header("Authorization", "Bearer " + token(List.of("ROLE_ADMIN"), null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void expiredBearerTokenIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/annuitants/reference/phases")
                        .header("Authorization", "Bearer " + token(
                                List.of("ROLE_EMPLOYEE"), 4321, Instant.now().minusSeconds(120))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshCookieRejectsUntrustedBrowserOrigin() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie("LAMSms_REFRESH", "opaque-token"))
                        .header("Origin", "https://untrusted.example"))
                .andExpect(status().isForbidden());
    }

    private String token(List<String> roles, Integer employeeCode) {
        return token(roles, employeeCode, Instant.now().plusSeconds(900));
    }

    private String token(List<String> roles, Integer employeeCode, Instant expiration) {
        Instant now = Instant.now();
        Instant issuedAt = expiration.isAfter(now) ? now : expiration.minusSeconds(60);
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("lamsms")
                .audience(List.of("lamsms-api"))
                .subject(UUID.randomUUID().toString())
                .issuedAt(issuedAt)
                .expiresAt(expiration)
                .claim("roles", roles);
        if (employeeCode != null) {
            claims.claim("employee_code", employeeCode);
        }
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims.build())).getTokenValue();
    }
}
