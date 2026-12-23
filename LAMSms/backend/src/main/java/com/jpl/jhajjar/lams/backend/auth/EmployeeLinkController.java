package com.jpl.jhajjar.lams.backend.auth;

import jakarta.validation.Valid;
import java.util.UUID;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/accounts")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Account administration")
public class EmployeeLinkController {
    private final ObjectProvider<AuthService> authServiceProvider;

    public EmployeeLinkController(ObjectProvider<AuthService> authServiceProvider) {
        this.authServiceProvider = authServiceProvider;
    }

    @PostMapping("/employee-link")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Link account to employee code", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<Void> linkEmployee(
            @Valid @RequestBody EmployeeLinkRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        if (jwt == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED);
        }
        AuthService authService = authServiceProvider.getIfAvailable();
        if (authService == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "Authentication database is not configured");
        }
        authService.linkEmployee(request.userId(), request.employeeCode(), UUID.fromString(jwt.getSubject()));
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{userId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Change account status", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<Void> setAccountStatus(
            @PathVariable UUID userId,
            @Valid @RequestBody AccountStatusRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        if (jwt == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED);
        }
        AuthService authService = authServiceProvider.getIfAvailable();
        if (authService == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "Authentication database is not configured");
        }
        authService.setAccountStatus(userId, request.status(), UUID.fromString(jwt.getSubject()));
        return ResponseEntity.noContent().build();
    }
}
