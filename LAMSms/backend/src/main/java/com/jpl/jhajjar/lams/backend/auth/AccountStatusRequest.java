package com.jpl.jhajjar.lams.backend.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record AccountStatusRequest(
        @NotBlank @Pattern(regexp = "ACTIVE|INACTIVE|LOCKED") String status) {
}
