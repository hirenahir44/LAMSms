package com.jpl.jhajjar.lams.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.server.ResponseStatusException;

class AuthServiceTest {
    private AuthRepository repository;
    private PasswordHasher passwordHasher;
    private JwtService jwtService;
    private AuthEmailService emailService;
    private AuthService service;

    @BeforeEach
    void setUp() {
        repository = mock(AuthRepository.class);
        passwordHasher = mock(PasswordHasher.class);
        jwtService = mock(JwtService.class);
        emailService = mock(AuthEmailService.class);
        service = new AuthService(repository, passwordHasher, jwtService, emailService, 30, 60, 5, 15);
    }

    @Test
    void registrationCreatesPendingEmailVerifiedAccountAndSendsVerification() {
        UserAccount pending = account(UUID.randomUUID(), null, "PENDING_VERIFICATION", false);
        when(repository.register(any(UUID.class), eq("Ada"), eq("Lovelace"), eq("ada@example.test"),
                eq("+15555550100"), eq("bcrypt-hash"))).thenReturn(pending);
        when(passwordHasher.hash("Secure-Pass1!")).thenReturn("bcrypt-hash");

        service.register(new RegisterRequest(
                " Ada ", " Lovelace ", "Ada@Example.Test", " +15555550100", "Secure-Pass1!"));

        verify(repository).register(any(UUID.class), eq("Ada"), eq("Lovelace"), eq("ada@example.test"),
                eq("+15555550100"), eq("bcrypt-hash"));
        verify(repository).addActionToken(eq(pending.id()), eq("VERIFY_EMAIL"), anyString(), any(Instant.class));
        verify(emailService).sendVerification(eq("ada@example.test"), anyString());
    }

    @Test
    void registrationReturnsConflictForDuplicateEmail() {
        when(passwordHasher.hash("Secure-Pass1!")).thenReturn("bcrypt-hash");
        when(repository.register(any(), anyString(), anyString(), anyString(), any(), anyString()))
                .thenThrow(new DuplicateKeyException("duplicate"));

        assertThatThrownBy(() -> service.register(new RegisterRequest(
                "Ada", "Lovelace", "ada@example.test", null, "Secure-Pass1!")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void loginIssuesAccessAndHashedRefreshTokensForVerifiedAccount() {
        UserAccount active = account(UUID.randomUUID(), null, "ACTIVE", true);
        when(repository.findByEmail("ada@example.test")).thenReturn(active);
        when(passwordHasher.matches("Secure-Pass1!", "password-hash")).thenReturn(true);
        when(jwtService.isConfigured()).thenReturn(true);
        when(jwtService.issue(active.authenticatedUser())).thenReturn("signed-jwt");
        when(jwtService.expiresInSeconds()).thenReturn(900L);

        IssuedTokens issued = service.login(
                new LoginRequest("Ada@Example.Test", "Secure-Pass1!"), "127.0.0.1", "test-agent");

        assertThat(issued.response().accessToken()).isEqualTo("signed-jwt");
        assertThat(issued.refreshToken()).isNotBlank().isNotEqualTo("signed-jwt");
        assertThat(issued.response().user().employeeCode()).isNull();
        verify(repository).recordSuccessfulLogin(eq(active.id()), anyString(), eq("127.0.0.1"), eq("test-agent"));
        verify(repository).insertRefreshToken(anyString(), eq(active.id()), any(UUID.class), any(Instant.class));
    }

    @Test
    void loginRejectsUnverifiedAccountAndRecordsFailure() {
        UserAccount pending = account(UUID.randomUUID(), null, "PENDING_VERIFICATION", false);
        when(repository.findByEmail("ada@example.test")).thenReturn(pending);
        when(passwordHasher.matches("Secure-Pass1!", "password-hash")).thenReturn(true);

        assertThatThrownBy(() -> service.login(
                new LoginRequest("ada@example.test", "Secure-Pass1!"), "127.0.0.1", "test-agent"))
                .isInstanceOf(BadCredentialsException.class);

        verify(repository).recordLoginAttempt(
                eq(pending.id()), anyString(), eq(false), eq("EMAIL_UNVERIFIED"), eq("127.0.0.1"), eq("test-agent"));
        verify(repository, never()).recordFailedLogin(any(), any(Integer.class), any(Integer.class));
    }

    @Test
    void refreshReuseRevokesTheWholeTokenFamily() {
        UUID familyId = UUID.randomUUID();
        AuthRepository.RefreshToken revoked = new AuthRepository.RefreshToken(
                UUID.randomUUID(), familyId, Instant.now().plusSeconds(120), true);
        when(repository.findRefreshToken(anyString())).thenReturn(revoked);

        assertThatThrownBy(() -> service.refresh("reused-refresh-token"))
                .isInstanceOf(BadCredentialsException.class);

        verify(repository).revokeRefreshFamily(familyId);
        verify(repository, never()).insertRefreshToken(anyString(), any(), any(), any());
    }

    private static UserAccount account(UUID id, Integer employeeCode, String status, boolean verified) {
        return new UserAccount(
                id, "Ada", "Lovelace", "ada@example.test", null, employeeCode,
                "password-hash", status, verified, 0, null, List.of("ROLE_USER"));
    }
}
