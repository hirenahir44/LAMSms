package com.jpl.jhajjar.lams.backend.auth;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

record UserAccount(
        UUID id,
        String firstName,
        String lastName,
        String email,
        String mobileNumber,
        Integer employeeCode,
        String passwordHash,
        String status,
        boolean emailVerified,
        int failedLoginAttempts,
        Instant lockedUntil,
        List<String> roles) {

    AuthenticatedUser authenticatedUser() {
        return new AuthenticatedUser(id, firstName, lastName, email, mobileNumber, employeeCode, roles);
    }

    boolean canAuthenticate(Instant now) {
        return "ACTIVE".equals(status)
                && emailVerified
                && (lockedUntil == null || !lockedUntil.isAfter(now));
    }
}
