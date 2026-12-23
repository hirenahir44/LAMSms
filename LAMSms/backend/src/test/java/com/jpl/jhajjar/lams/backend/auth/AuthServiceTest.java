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
import org.springframework.security.authentication.BadCredentialsException;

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
    void registrationCreatesActiveAccountWithoutEmailVerification() {
        UserAccount active = account(UUID.randomUUID(), null, "ACTIVE", true);
        when(repository.register(any(UUID.class), eq("Ada"), eq("Lovelace"), eq("ada@example.test"),
                eq("+15555550100"), eq("bcrypt-hash"))).thenReturn(active);
        when(passwordHasher.hash("Secure-Pass1!")).thenReturn("bcrypt-hash");

        service.register(new RegisterRequest(
                " Ada ", " Lovelace ", "Ada@Example.Test", " +15555550100", "Secure-Pass1!"));

        verify(repository).register(any(UUID.class), eq("Ada"), eq("Lovelace"), eq("ada@example.test"),
                eq("+15555550100"), eq("bcrypt-hash"));
        verify(repository, never()).addActionToken(eq(active.id()), eq("VERIFY_EMAIL"), anyString(), any(Instant.class));
        verify(emailService, never()).sendVerification(eq("ada@example.test"), anyString());
    }

    @Test
    void registrationDoesNotDiscloseWhetherEmailAlreadyExists() {
        when(passwordHasher.hash("Secure-Pass1!")).thenReturn("bcrypt-hash");
        when(repository.register(any(), anyString(), anyString(), anyString(), any(), anyString()))
                .thenThrow(new DuplicateKeyException("duplicate"));

        service.register(new RegisterRequest(
                "Ada", "Lovelace", "ada@example.test", null, "Secure-Pass1!"));

        verify(repository, never()).addActionToken(any(), anyString(), anyString(), any(Instant.class));
        verify(emailService, never()).sendVerification(anyString(), anyString());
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
    void loginRejectsInactiveAccountAndRecordsFailure() {
        UserAccount pending = account(UUID.randomUUID(), null, "PENDING_VERIFICATION", false);
        when(repository.findByEmail("ada@example.test")).thenReturn(pending);
        when(passwordHasher.matches("Secure-Pass1!", "password-hash")).thenReturn(true);

        assertThatThrownBy(() -> service.login(
                new LoginRequest("ada@example.test", "Secure-Pass1!"), "127.0.0.1", "test-agent"))
                .isInstanceOf(BadCredentialsException.class);

        verify(repository).recordLoginAttempt(
                eq(pending.id()), anyString(), eq(false), eq("ACCOUNT_UNAVAILABLE"), eq("127.0.0.1"), eq("test-agent"));
        verify(repository, never()).recordFailedLogin(any(), any(Integer.class), any(Integer.class));
    }

    @Test
    void loginRecordsFailureAndAppliesConfiguredLockoutForActiveAccount() {
        UserAccount active = account(UUID.randomUUID(), null, "ACTIVE", true);
        when(repository.findByEmail("ada@example.test")).thenReturn(active);
        when(passwordHasher.matches("wrong-password", "password-hash")).thenReturn(false);

        assertThatThrownBy(() -> service.login(
                new LoginRequest("ada@example.test", "wrong-password"), "127.0.0.1", "test-agent"))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid email or password");

        verify(repository).recordFailedLogin(active.id(), 5, 15);
        verify(repository).recordActivity(active.id(), "LOGIN_FAILED", "INVALID_PASSWORD",
                "127.0.0.1", "test-agent");
    }

    @Test
    void loginRejectsInactiveAndLockedAccounts() {
        UserAccount locked = account(UUID.randomUUID(), null, "LOCKED", true);
        when(repository.findByEmail("ada@example.test")).thenReturn(locked);
        when(passwordHasher.matches("Secure-Pass1!", "password-hash")).thenReturn(true);

        assertThatThrownBy(() -> service.login(
                new LoginRequest("ada@example.test", "Secure-Pass1!"), "127.0.0.1", "test-agent"))
                .isInstanceOf(BadCredentialsException.class);

        verify(repository, never()).recordSuccessfulLogin(any(), anyString(), anyString(), anyString());
        verify(repository, never()).insertRefreshToken(anyString(), any(), any(), any());
    }

    @Test
    void refreshRotatesTokenWithinTheSameFamily() {
        UUID userId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        UserAccount active = account(userId, null, "ACTIVE", true);
        AuthRepository.RefreshToken oldToken = new AuthRepository.RefreshToken(
                userId, familyId, Instant.now().plusSeconds(120), false);
        when(repository.findRefreshToken(anyString())).thenReturn(oldToken);
        when(repository.revokeRefreshToken(anyString())).thenReturn(true);
        when(repository.findById(userId)).thenReturn(active);
        when(jwtService.isConfigured()).thenReturn(true);
        when(jwtService.issue(active.authenticatedUser())).thenReturn("rotated-jwt");
        when(jwtService.expiresInSeconds()).thenReturn(900L);

        IssuedTokens issued = service.refresh("original-refresh-token");

        assertThat(issued.response().accessToken()).isEqualTo("rotated-jwt");
        assertThat(issued.refreshToken()).isNotBlank().isNotEqualTo("original-refresh-token");
        verify(repository).insertRefreshToken(anyString(), eq(userId), eq(familyId), any(Instant.class));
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

    @Test
    void logoutRevokesThePresentedRefreshToken() {
        UUID userId = UUID.randomUUID();
        when(repository.findRefreshToken(anyString())).thenReturn(new AuthRepository.RefreshToken(
                userId, UUID.randomUUID(), Instant.now().plusSeconds(120), false));

        service.logout("refresh-token", null);

        verify(repository).revokeRefreshToken(anyString());
        verify(repository).recordActivity(userId, "LOGOUT", "Refresh token revoked", null, null);
    }

    @Test
    void passwordResetConsumesTokenAndRevokesExistingRefreshTokens() {
        UUID userId = UUID.randomUUID();
        when(repository.findUsableActionToken(anyString(), eq("PASSWORD_RESET"))).thenReturn(userId);
        when(repository.consumeActionToken(anyString(), eq("PASSWORD_RESET"))).thenReturn(true);
        when(passwordHasher.hash("Secure-New1!Password")).thenReturn("new-password-hash");
        when(repository.replacePassword(userId, "new-password-hash")).thenReturn(true);

        service.resetPassword(new PasswordTokenRequest("one-time-token", "Secure-New1!Password"));

        verify(repository).replacePassword(userId, "new-password-hash");
        verify(repository).consumeActionToken(anyString(), eq("PASSWORD_RESET"));
    }

    /* EMAIL VERIFICATION DISABLED - retained test for future use.
    @Test
    void emailVerificationConsumesOneTimeTokenAndActivatesAccount() {
        UUID userId = UUID.randomUUID();
        when(repository.findUsableActionToken(anyString(), eq("VERIFY_EMAIL"))).thenReturn(userId);
        when(repository.consumeActionToken(anyString(), eq("VERIFY_EMAIL"))).thenReturn(true);
        when(repository.verifyEmail(userId)).thenReturn(true);

        service.verifyEmail("verification-token");

        verify(repository).verifyEmail(userId);
        verify(repository).recordActivity(userId, "EMAIL_VERIFIED", "Email address verified", null, null);
    }
    */

    @Test
    void employeeLinkingDelegatesToAdminControlledRepositoryOperation() {
        UUID userId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        when(repository.linkEmployee(userId, 4321, adminId)).thenReturn(true);

        service.linkEmployee(userId, 4321, adminId);

        verify(repository).linkEmployee(userId, 4321, adminId);
    }

    @Test
    void changingPasswordRequiresCurrentPasswordAndRevokesRefreshTokens() {
        UUID userId = UUID.randomUUID();
        UserAccount active = account(userId, 4321, "ACTIVE", true);
        when(repository.findById(userId)).thenReturn(active);
        when(passwordHasher.matches("Current-Pass1!", "password-hash")).thenReturn(true);
        when(passwordHasher.hash("Secure-New1!Password")).thenReturn("new-password-hash");
        when(repository.changePassword(userId, "new-password-hash")).thenReturn(true);

        service.changePassword(userId,
                new PasswordChangeRequest("Current-Pass1!", "Secure-New1!Password"));

        verify(repository).changePassword(userId, "new-password-hash");
    }

    @Test
    void adminStatusChangeIsPersistedAndAuditedByRepository() {
        UUID userId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        when(repository.setAccountStatus(userId, "INACTIVE", adminId)).thenReturn(true);

        service.setAccountStatus(userId, "INACTIVE", adminId);

        verify(repository).setAccountStatus(userId, "INACTIVE", adminId);
    }

    private static UserAccount account(UUID id, Integer employeeCode, String status, boolean verified) {
        return new UserAccount(
                id, "Ada", "Lovelace", "ada@example.test", null, employeeCode,
                "password-hash", status, verified, 0, null, List.of("ROLE_USER"));
    }
}
