package com.jpl.jhajjar.lams.backend.auth;

import java.util.List;
import java.util.UUID;

public record AuthenticatedUser(
        UUID id,
        String firstName,
        String lastName,
        String email,
        String mobileNumber,
        Integer employeeCode,
        List<String> roles) {
}
