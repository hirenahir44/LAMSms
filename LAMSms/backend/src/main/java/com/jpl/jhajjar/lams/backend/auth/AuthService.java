package com.jpl.jhajjar.lams.backend.auth;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

public class AuthService {
    private final AuthRepository repository;
    private final PasswordHasher passwordHasher;
    private final JwtService jwtService;
    private final AuthEmailService emailService;
    private final long refreshTokenDays;
    private final long actionTokenMinutes;
    private final int failedAttemptLimit;
    private final int lockoutMinutes;

    public AuthService(
            AuthRepository repository,
            PasswordHasher passwordHasher,
            JwtService jwtService,
            AuthEmailService emailService,
            @Value("${lams.auth.refresh-token-days:30}") long refreshTokenDays,
            @Value("${lams.auth.action-token-minutes:60}") long actionTokenMinutes,
            @Value("${lams.auth.failed-attempt-limit:5}") int failedAttemptLimit,
            @Value("${lams.auth.lockout-minutes:15}") int lockoutMinutes) {
        this.repository = repository;
        this.passwordHasher = passwordHasher;
        this.jwtService = jwtService;
        this.emailService = emailService;
        this.refreshTokenDays = refreshTokenDays;
        this.actionTokenMinutes = actionTokenMinutes;
        this.failedAttemptLimit = failedAttemptLimit;
        this.lockoutMinutes = lockoutMinutes;
    }

    @Transactional
    public void register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        UserAccount account;
        try {
            account = repository.register(
                    UUID.randomUUID(),
                    request.firstName().trim(),
                    request.lastName().trim(),
                    email,
                    request.mobileNumber() == null || request.mobileNumber().isBlank()
                            ? null : request.mobileNumber().trim(),
                    passwordHasher.hash(request.password()));
        } catch (DuplicateKeyException exception) {
            return;
        }
        // EMAIL VERIFICATION DISABLED FOR SIMPLE REGISTRATION.
        // Future implementation: uncomment the lines below to send verification.
        // String token = createActionToken(account.id(), "VERIFY_EMAIL");
        // emailService.sendVerification(account.email(), token);
    }

    @Transactional(noRollbackFor = BadCredentialsException.class)
    public IssuedTokens login(LoginRequest request, String ipAddress, String userAgent) {
        String email = normalizeEmail(request.email());
        UserAccount account = repository.findByEmail(email);
        if (account != null && account.lockedUntil() != null
                && !account.lockedUntil().isAfter(Instant.now())) {
            repository.unlockIfExpired(account.id());
            account = repository.findById(account.id());
        }

        boolean passwordMatches = passwordHasher.matches(
                request.password(), account == null ? null : account.passwordHash());
        if (!passwordMatches || account == null || !account.canAuthenticate(Instant.now())) {
            String reason = account == null ? "UNKNOWN_ACCOUNT"
                    // EMAIL VERIFICATION DISABLED: email_verified no longer blocks login.
                    // Future re-enable by restoring: !account.emailVerified() ? "EMAIL_UNVERIFIED" :
                    : !account.status().equals("ACTIVE") ? "ACCOUNT_UNAVAILABLE"
                    : "INVALID_PASSWORD";
            repository.recordLoginAttempt(account == null ? null : account.id(),
                    TokenHasher.hash(email), false, reason, ipAddress, userAgent);
            if (account != null && account.status().equals("ACTIVE")) {
                repository.recordFailedLogin(account.id(), failedAttemptLimit, lockoutMinutes);
                repository.recordActivity(account.id(), "LOGIN_FAILED", reason, ipAddress, userAgent);
            }
            throw new BadCredentialsException("Invalid email or password");
        }

        repository.recordSuccessfulLogin(
                account.id(), TokenHasher.hash(email), ipAddress, userAgent);
        return issueTokens(account, UUID.randomUUID());
    }

    @Transactional(noRollbackFor = BadCredentialsException.class)
    public IssuedTokens refresh(String presentedToken) {
        if (presentedToken == null || presentedToken.isBlank()) {
            throw new BadCredentialsException("Invalid refresh token");
        }
        String oldHash = TokenHasher.hash(presentedToken);
        AuthRepository.RefreshToken oldToken = repository.findRefreshToken(oldHash);
        if (oldToken == null) {
            throw new BadCredentialsException("Invalid refresh token");
        }
        if (oldToken.revoked() || !oldToken.expiresAt().isAfter(Instant.now())) {
            repository.revokeRefreshFamily(oldToken.familyId());
            throw new BadCredentialsException("Invalid refresh token");
        }
        if (!repository.revokeRefreshToken(oldHash)) {
            repository.revokeRefreshFamily(oldToken.familyId());
            throw new BadCredentialsException("Invalid refresh token");
        }
        UserAccount account = findAccountWithExpiredLockReleased(oldToken.userId());
        if (account == null || !account.canAuthenticate(Instant.now())) {
            repository.revokeRefreshFamily(oldToken.familyId());
            throw new BadCredentialsException("Invalid refresh token");
        }
        repository.recordActivity(account.id(), "REFRESH_TOKEN_ROTATED", "Refresh token rotated", null, null);
        return issueTokens(account, oldToken.familyId());
    }

    @Transactional
    public void logout(String refreshToken, UUID authenticatedUserId) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            AuthRepository.RefreshToken token = repository.findRefreshToken(TokenHasher.hash(refreshToken));
            repository.revokeRefreshToken(TokenHasher.hash(refreshToken));
            if (token != null) {
                repository.recordActivity(token.userId(), "LOGOUT", "Refresh token revoked", null, null);
            }
        } else if (authenticatedUserId != null) {
            repository.revokeAllRefreshTokens(authenticatedUserId);
            repository.recordActivity(authenticatedUserId, "LOGOUT", "All refresh tokens revoked", null, null);
        }
    }

    /* EMAIL VERIFICATION DISABLED - retained for future use.
    @Transactional
    public void verifyEmail(String token) {
        UUID userId = consumeActionToken(token, "VERIFY_EMAIL");
        if (!repository.verifyEmail(userId)) {
            throw new BadCredentialsException("Invalid or expired verification token");
        }
        repository.recordActivity(userId, "EMAIL_VERIFIED", "Email address verified", null, null);
    }
    */

    @Transactional
    public void requestPasswordReset(String email) {
        UserAccount account = repository.findByEmail(normalizeEmail(email));
        if (account != null && account.emailVerified()
                && ("ACTIVE".equals(account.status()) || "LOCKED".equals(account.status()))) {
            emailService.sendPasswordReset(
                    account.email(), createActionToken(account.id(), "PASSWORD_RESET"));
        }
    }

    @Transactional
    public void resetPassword(PasswordTokenRequest request) {
        UUID userId = consumeActionToken(request.token(), "PASSWORD_RESET");
        if (!repository.replacePassword(userId, passwordHasher.hash(request.password()))) {
            throw new BadCredentialsException("Invalid or expired password reset token");
        }
    }

    /* EMAIL VERIFICATION DISABLED - retained for future use.
    @Transactional
    public void requestVerification(String email) {
        UserAccount account = repository.findByEmail(normalizeEmail(email));
        if (account != null && "PENDING_VERIFICATION".equals(account.status())) {
            emailService.sendVerification(
                    account.email(), createActionToken(account.id(), "VERIFY_EMAIL"));
        }
    }
    */

    public AuthenticatedUser currentUser(UUID userId) {
        UserAccount current = findAccountWithExpiredLockReleased(userId);
        if (current == null || !current.canAuthenticate(Instant.now())) {
            throw new BadCredentialsException("Account is no longer active");
        }
        return current.authenticatedUser();
    }

    @Transactional
    public void changePassword(UUID userId, PasswordChangeRequest request) {
        UserAccount account = repository.findById(userId);
        if (account == null || !account.canAuthenticate(Instant.now())
                || !passwordHasher.matches(request.currentPassword(), account.passwordHash())) {
            throw new BadCredentialsException("Current password is incorrect");
        }
        if (!repository.changePassword(userId, passwordHasher.hash(request.newPassword()))) {
            throw new BadCredentialsException("Password could not be changed");
        }
    }

    @Transactional
    public void linkEmployee(UUID userId, int employeeCode, UUID performedBy) {
        try {
            if (!repository.linkEmployee(userId, employeeCode, performedBy)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Account is unavailable or already linked");
            }
        } catch (DuplicateKeyException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Employee code is already linked to another account");
        }
    }

    @Transactional
    public void setAccountStatus(UUID userId, String status, UUID performedBy) {
        if (!repository.setAccountStatus(userId, status, performedBy)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Verified account not found");
        }
    }

    private UUID consumeActionToken(String rawToken, String purpose) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new BadCredentialsException("Invalid or expired token");
        }
        String tokenHash = TokenHasher.hash(rawToken);
        UUID userId = repository.findUsableActionToken(tokenHash, purpose);
        if (userId == null || !repository.consumeActionToken(tokenHash, purpose)) {
            throw new BadCredentialsException("Invalid or expired token");
        }
        return userId;
    }

    private String createActionToken(UUID userId, String purpose) {
        repository.consumeOutstandingActionTokens(userId, purpose);
        String token = TokenHasher.createToken();
        repository.addActionToken(
                userId, purpose, TokenHasher.hash(token),
                Instant.now().plusSeconds(actionTokenMinutes * 60));
        return token;
    }

    private UserAccount findAccountWithExpiredLockReleased(UUID userId) {
        UserAccount account = repository.findById(userId);
        if (account != null && account.lockedUntil() != null
                && !account.lockedUntil().isAfter(Instant.now())) {
            repository.unlockIfExpired(userId);
            account = repository.findById(userId);
        }
        return account;
    }

    private IssuedTokens issueTokens(UserAccount account, UUID familyId) {
        if (refreshTokenDays <= 0 || !jwtService.isConfigured()) {
            throw new IllegalStateException("Authentication token configuration is incomplete");
        }
        AuthenticatedUser user = account.authenticatedUser();
        String accessToken = jwtService.issue(user);
        String refreshToken = TokenHasher.createToken();
        repository.insertRefreshToken(
                TokenHasher.hash(refreshToken),
                account.id(),
                familyId,
                Instant.now().plusSeconds(refreshTokenDays * 86_400));
        return new IssuedTokens(
                new AuthTokenResponse(accessToken, "Bearer", jwtService.expiresInSeconds(), user),
                refreshToken);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
