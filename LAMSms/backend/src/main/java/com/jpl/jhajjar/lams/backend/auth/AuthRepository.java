package com.jpl.jhajjar.lams.backend.auth;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

public class AuthRepository {
    private static final String ACCOUNT_COLUMNS = """
            a.user_id, a.first_name, a.last_name, a.email, a.mobile_number, a.employee_code,
            a.password_hash, a.account_status, a.email_verified, a.failed_login_attempts,
            a.locked_until
            """;

    private static final RowMapper<UserAccount> ACCOUNT_MAPPER = (rs, rowNum) -> {
        int employeeCode = rs.getInt("employee_code");
        Integer linkedEmployeeCode = rs.wasNull() ? null : employeeCode;
        Timestamp lockedUntil = rs.getTimestamp("locked_until");
        return new UserAccount(
                UUID.fromString(rs.getString("user_id")),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("email"),
                rs.getString("mobile_number"),
                linkedEmployeeCode,
                rs.getString("password_hash"),
                rs.getString("account_status"),
                rs.getBoolean("email_verified"),
                rs.getInt("failed_login_attempts"),
                lockedUntil == null ? null : lockedUntil.toInstant(),
                new ArrayList<>());
    };

    private final JdbcTemplate jdbc;

    public AuthRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public UserAccount findByEmail(String email) {
        List<UserAccount> accounts = jdbc.query(
                "SELECT " + ACCOUNT_COLUMNS + " FROM lams_auth.accounts a WHERE a.email = ?",
                ACCOUNT_MAPPER, email);
        return accounts.isEmpty() ? null : withRoles(accounts.get(0));
    }

    public UserAccount findById(UUID userId) {
        List<UserAccount> accounts = jdbc.query(
                "SELECT " + ACCOUNT_COLUMNS + " FROM lams_auth.accounts a WHERE a.user_id = ?",
                ACCOUNT_MAPPER, userId);
        return accounts.isEmpty() ? null : withRoles(accounts.get(0));
    }

    public UserAccount register(
            UUID userId,
            String firstName,
            String lastName,
            String email,
            String mobileNumber,
            String passwordHash) {
        jdbc.update("""
                INSERT INTO lams_auth.accounts
                    (user_id, first_name, last_name, email, mobile_number, employee_code,
                     password_hash, account_status, email_verified, created_at, updated_at)
                /* EMAIL VERIFICATION DISABLED: keep this account active immediately.
                   Future re-enable by restoring PENDING_VERIFICATION and email_verified = 0.
                VALUES (?, ?, ?, ?, ?, NULL, ?, 'PENDING_VERIFICATION', 0,
                        SYSUTCDATETIME(), SYSUTCDATETIME()) */
                VALUES (?, ?, ?, ?, ?, NULL, ?, 'ACTIVE', 1,
                        SYSUTCDATETIME(), SYSUTCDATETIME())
                """, userId, firstName, lastName, email, mobileNumber, passwordHash);
        jdbc.update("INSERT INTO lams_auth.user_roles (user_id, role_code) VALUES (?, 'ROLE_USER')", userId);
        recordActivity(userId, "REGISTRATION", "Account registered", null, null);
        return findById(userId);
    }

    public void addActionToken(UUID userId, String purpose, String tokenHash, Instant expiresAt) {
        jdbc.update("""
                INSERT INTO lams_auth.action_tokens (token_hash, user_id, purpose, expires_at)
                VALUES (?, ?, ?, ?)
                """, tokenHash, userId, purpose, Timestamp.from(expiresAt));
    }

    public void consumeOutstandingActionTokens(UUID userId, String purpose) {
        jdbc.update("""
                UPDATE lams_auth.action_tokens SET consumed_at = SYSUTCDATETIME()
                WHERE user_id = ? AND purpose = ? AND consumed_at IS NULL
                """, userId, purpose);
    }

    public UUID findUsableActionToken(String tokenHash, String purpose) {
        List<UUID> ids = jdbc.query("""
                SELECT user_id FROM lams_auth.action_tokens
                WHERE token_hash = ? AND purpose = ? AND consumed_at IS NULL
                    AND expires_at > SYSUTCDATETIME()
                """, (rs, rowNum) -> UUID.fromString(rs.getString(1)), tokenHash, purpose);
        return ids.isEmpty() ? null : ids.get(0);
    }

    public boolean consumeActionToken(String tokenHash, String purpose) {
        return jdbc.update("""
                UPDATE lams_auth.action_tokens SET consumed_at = SYSUTCDATETIME()
                WHERE token_hash = ? AND purpose = ? AND consumed_at IS NULL
                    AND expires_at > SYSUTCDATETIME()
                """, tokenHash, purpose) == 1;
    }

    public boolean verifyEmail(UUID userId) {
        return jdbc.update("""
                UPDATE lams_auth.accounts
                SET email_verified = 1, account_status = 'ACTIVE', updated_at = SYSUTCDATETIME()
                WHERE user_id = ? AND account_status = 'PENDING_VERIFICATION' AND email_verified = 0
                """, userId) == 1;
    }

    public boolean replacePassword(UUID userId, String passwordHash) {
        int updated = jdbc.update("""
                UPDATE lams_auth.accounts
                SET password_hash = ?, failed_login_attempts = 0, locked_until = NULL,
                    account_status = CASE WHEN account_status = 'LOCKED' THEN 'ACTIVE' ELSE account_status END,
                    updated_at = SYSUTCDATETIME()
                WHERE user_id = ? AND account_status IN ('ACTIVE', 'LOCKED') AND email_verified = 1
                """, passwordHash, userId);
        if (updated == 1) {
            revokeAllRefreshTokens(userId);
            recordActivity(userId, "PASSWORD_RESET", "Password reset", null, null);
        }
        return updated == 1;
    }

    public boolean changePassword(UUID userId, String passwordHash) {
        int updated = jdbc.update("""
                UPDATE lams_auth.accounts
                SET password_hash = ?, failed_login_attempts = 0, locked_until = NULL,
                    updated_at = SYSUTCDATETIME()
                WHERE user_id = ? AND account_status = 'ACTIVE' AND email_verified = 1
                """, passwordHash, userId);
        if (updated == 1) {
            revokeAllRefreshTokens(userId);
            recordActivity(userId, "PASSWORD_CHANGED", "Password changed", null, null);
        }
        return updated == 1;
    }

    public void insertRefreshToken(String tokenHash, UUID userId, UUID familyId, Instant expiresAt) {
        jdbc.update("""
                INSERT INTO lams_auth.refresh_tokens (token_hash, user_id, family_id, expires_at)
                VALUES (?, ?, ?, ?)
                """, tokenHash, userId, familyId, Timestamp.from(expiresAt));
        recordActivity(userId, "REFRESH_TOKEN_CREATED", "Refresh token issued", null, null);
    }

    public RefreshToken findRefreshToken(String tokenHash) {
        List<RefreshToken> tokens = jdbc.query("""
                SELECT user_id, family_id, expires_at, revoked_at
                FROM lams_auth.refresh_tokens WHERE token_hash = ?
                """, (rs, rowNum) -> new RefreshToken(
                UUID.fromString(rs.getString("user_id")),
                UUID.fromString(rs.getString("family_id")),
                rs.getTimestamp("expires_at").toInstant(),
                rs.getTimestamp("revoked_at") != null), tokenHash);
        return tokens.isEmpty() ? null : tokens.get(0);
    }

    public boolean revokeRefreshToken(String tokenHash) {
        return jdbc.update("""
                UPDATE lams_auth.refresh_tokens SET revoked_at = SYSUTCDATETIME()
                WHERE token_hash = ? AND revoked_at IS NULL
                """, tokenHash) == 1;
    }

    public void revokeRefreshFamily(UUID familyId) {
        jdbc.update("""
                UPDATE lams_auth.refresh_tokens SET revoked_at = SYSUTCDATETIME()
                WHERE family_id = ? AND revoked_at IS NULL
                """, familyId);
    }

    public void revokeAllRefreshTokens(UUID userId) {
        jdbc.update("""
                UPDATE lams_auth.refresh_tokens SET revoked_at = SYSUTCDATETIME()
                WHERE user_id = ? AND revoked_at IS NULL
                """, userId);
    }

    public void recordLoginAttempt(
            UUID userId, String emailHash, boolean succeeded, String reason, String ipAddress, String userAgent) {
        jdbc.update("""
                INSERT INTO lams_auth.login_history
                    (user_id, email_hash, succeeded, failure_reason, ip_address, user_agent)
                VALUES (?, ?, ?, ?, ?, ?)
                """, userId, emailHash, succeeded, reason, ipAddress, truncate(userAgent, 256));
    }

    public void recordFailedLogin(UUID userId, int threshold, int lockMinutes) {
        if (userId == null) {
            return;
        }
        jdbc.update("""
                UPDATE lams_auth.accounts
                SET failed_login_attempts = failed_login_attempts + 1,
                    account_status = CASE WHEN failed_login_attempts + 1 >= ?
                        THEN 'LOCKED' ELSE account_status END,
                    locked_until = CASE WHEN failed_login_attempts + 1 >= ?
                        THEN DATEADD(MINUTE, ?, SYSUTCDATETIME()) ELSE locked_until END,
                    updated_at = SYSUTCDATETIME()
                WHERE user_id = ? AND account_status IN ('ACTIVE', 'LOCKED')
                """, threshold, threshold, lockMinutes, userId);
    }

    public void unlockIfExpired(UUID userId) {
        jdbc.update("""
                UPDATE lams_auth.accounts
                SET account_status = 'ACTIVE', failed_login_attempts = 0, locked_until = NULL,
                    updated_at = SYSUTCDATETIME()
                WHERE user_id = ? AND account_status = 'LOCKED'
                    AND locked_until <= SYSUTCDATETIME()
                """, userId);
    }

    public void recordSuccessfulLogin(
            UUID userId, String emailHash, String ipAddress, String userAgent) {
        jdbc.update("""
                UPDATE lams_auth.accounts
                SET failed_login_attempts = 0, locked_until = NULL,
                    last_login_at = SYSUTCDATETIME(), updated_at = SYSUTCDATETIME()
                WHERE user_id = ? AND account_status = 'ACTIVE'
                """, userId);
        recordLoginAttempt(userId, emailHash, true, null, ipAddress, userAgent);
        recordActivity(userId, "LOGIN_SUCCESS", "Successful login", ipAddress, userAgent);
    }

    public boolean linkEmployee(UUID userId, int employeeCode, UUID performedBy) {
        int updated = jdbc.update("""
                UPDATE lams_auth.accounts
                SET employee_code = ?, updated_at = SYSUTCDATETIME()
                WHERE user_id = ? AND employee_code IS NULL AND account_status = 'ACTIVE'
                """, employeeCode, userId);
        if (updated != 1) {
            return false;
        }
        jdbc.update("""
                INSERT INTO lams_auth.user_roles (user_id, role_code)
                VALUES (?, 'ROLE_EMPLOYEE')
                """, userId);
        recordActivity(userId, "EMPLOYEE_LINKED", "Employee account linked by administrator",
                null, null);
        if (performedBy != null) {
            recordActivity(performedBy, "EMPLOYEE_LINKED_BY_ADMIN", "Linked employee account " + userId,
                    null, null);
        }
        return true;
    }

    public boolean setAccountStatus(UUID userId, String status, UUID performedBy) {
        int updated = jdbc.update("""
                UPDATE lams_auth.accounts
                SET account_status = ?,
                    failed_login_attempts = CASE WHEN ? = 'ACTIVE' THEN 0 ELSE failed_login_attempts END,
                    locked_until = NULL,
                    updated_at = SYSUTCDATETIME()
                WHERE user_id = ? AND email_verified = 1
                """, status, status, userId);
        if (updated != 1) {
            return false;
        }
        if (!"ACTIVE".equals(status)) {
            revokeAllRefreshTokens(userId);
        }
        String activity = "ACTIVE".equals(status) ? "ACCOUNT_ACTIVATED" : "ACCOUNT_DEACTIVATED";
        recordActivity(userId, activity, "Account status changed to " + status, null, null);
        if (performedBy != null && !performedBy.equals(userId)) {
            recordActivity(performedBy, "ACCOUNT_STATUS_CHANGED", "Changed account status for " + userId,
                    null, null);
        }
        return true;
    }

    public void recordActivity(
            UUID userId, String activityType, String description, String ipAddress, String userAgent) {
        jdbc.update("""
                INSERT INTO lams_auth.activity_logs
                    (user_id, activity_type, description, ip_address, user_agent)
                VALUES (?, ?, ?, ?, ?)
                """, userId, activityType, description, ipAddress, truncate(userAgent, 256));
    }

    private UserAccount withRoles(UserAccount account) {
        List<String> roles = jdbc.query("""
                SELECT role_code FROM lams_auth.user_roles WHERE user_id = ? ORDER BY role_code
                """, (rs, rowNum) -> rs.getString(1), account.id());
        return new UserAccount(account.id(), account.firstName(), account.lastName(),
                account.email(), account.mobileNumber(), account.employeeCode(), account.passwordHash(),
                account.status(), account.emailVerified(), account.failedLoginAttempts(),
                account.lockedUntil(), roles);
    }

    private static String truncate(String value, int maxLength) {
        return value == null ? null : value.substring(0, Math.min(value.length(), maxLength));
    }

    public record RefreshToken(UUID userId, UUID familyId, Instant expiresAt, boolean revoked) {
    }
}
