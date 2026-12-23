package com.jpl.jhajjar.lams.backend.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.UUID;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Registration, email verification, login, token refresh, and account recovery")
public class AuthController {
    private static final String REFRESH_COOKIE = "LAMSms_REFRESH";
    private static final String REFRESH_COOKIE_PATH = "/api/v1/auth";

    private final ObjectProvider<AuthService> serviceProvider;
    private final long refreshTokenDays;
    private final boolean secureCookie;
    private final String allowedOrigin;

    public AuthController(
            ObjectProvider<AuthService> serviceProvider,
            @Value("${lams.auth.refresh-token-days:30}") long refreshTokenDays,
            @Value("${lams.auth.refresh-cookie-secure:false}") boolean secureCookie,
            @Value("${lams.cors.angular-origin}") String allowedOrigin) {
        this.serviceProvider = serviceProvider;
        this.refreshTokenDays = refreshTokenDays;
        this.secureCookie = secureCookie;
        this.allowedOrigin = allowedOrigin;
    }

    @PostMapping("/register")
    @Operation(summary = "Register an account", description = "Creates an unlinked account and sends an email verification link.")
    public ResponseEntity<Void> register(@Valid @RequestBody RegisterRequest request) {
        service().register(request);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in", description = "Returns a short-lived access JWT and sets a rotating HttpOnly refresh cookie.")
    public ResponseEntity<AuthTokenResponse> login(
            @Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        try {
            IssuedTokens issued = service().login(
                    request, servletRequest.getRemoteAddr(), servletRequest.getHeader("User-Agent"));
            return ResponseEntity.ok()
                    .header(HttpHeaders.SET_COOKIE, refreshCookie(issued.refreshToken(), refreshTokenDays))
                    .body(issued.response());
        } catch (BadCredentialsException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
    }

    @PostMapping("/refresh")
    @Operation(summary = "Refresh access token", description = "Rotates the HttpOnly refresh cookie and issues a new access JWT.")
    public ResponseEntity<AuthTokenResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            HttpServletRequest request) {
        requireTrustedOrigin(request);
        try {
            IssuedTokens issued = service().refresh(refreshToken);
            return ResponseEntity.ok()
                    .header(HttpHeaders.SET_COOKIE, refreshCookie(issued.refreshToken(), refreshTokenDays))
                    .body(issued.response());
        } catch (BadCredentialsException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        }
    }

    @PostMapping("/logout")
    @Operation(summary = "Sign out", description = "Revokes the refresh token and clears its HttpOnly cookie.")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest request) {
        if (refreshToken != null) {
            requireTrustedOrigin(request);
        }
        UUID userId = jwt == null ? null : UUID.fromString(jwt.getSubject());
        service().logout(refreshToken, userId);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookie("", 0))
                .build();
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get current account", security = @SecurityRequirement(name = "bearerAuth"))
    public AuthenticatedUser me(@AuthenticationPrincipal Jwt jwt) {
        if (jwt == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        try {
            return service().currentUser(UUID.fromString(jwt.getSubject()));
        } catch (BadCredentialsException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
    }

    /* EMAIL VERIFICATION DISABLED - retained for future use.
    @PostMapping("/verify-email")
    @Operation(summary = "Verify email address")
    public ResponseEntity<Void> verifyEmail(@Valid @RequestBody TokenRequest request) {
        try {
            service().verifyEmail(request.token());
            return ResponseEntity.noContent().build();
        } catch (BadCredentialsException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired verification token");
        }
    }

    @PostMapping("/verification-requests")
    @Operation(summary = "Resend verification email")
    public ResponseEntity<Void> requestVerification(@Valid @RequestBody EmailRequest request) {
        service().requestVerification(request.email());
        return ResponseEntity.accepted().build();
    }
    */

    @PostMapping("/password-reset-requests")
    @Operation(summary = "Request password reset")
    public ResponseEntity<Void> requestPasswordReset(@Valid @RequestBody EmailRequest request) {
        service().requestPasswordReset(request.email());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/password-resets")
    @Operation(summary = "Set password using reset token")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody PasswordTokenRequest request) {
        try {
            service().resetPassword(request);
            return ResponseEntity.noContent().build();
        } catch (BadCredentialsException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired reset token");
        }
    }

    @PostMapping("/password-changes")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Change password", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody PasswordChangeRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        if (jwt == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        try {
            service().changePassword(UUID.fromString(jwt.getSubject()), request);
            return ResponseEntity.noContent().build();
        } catch (BadCredentialsException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Current password is incorrect");
        }
    }

    private AuthService service() {
        AuthService service = serviceProvider.getIfAvailable();
        if (service == null) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Authentication database is not configured");
        }
        return service;
    }

    private String refreshCookie(String value, long maxAgeDays) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Strict")
                .path(REFRESH_COOKIE_PATH)
                .maxAge(maxAgeDays == 0 ? Duration.ZERO : Duration.ofDays(maxAgeDays))
                .build()
                .toString();
    }

    private void requireTrustedOrigin(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        if (origin != null && !allowedOrigin.equals(origin)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Request origin is not allowed");
        }
    }
}
