package com.jpl.jhajjar.lams.backend.auth;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record EmployeeLinkRequest(
        @NotNull UUID userId,
        @NotNull @Positive Integer employeeCode) {
}
