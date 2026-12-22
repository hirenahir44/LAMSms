package com.jpl.jhajjar.lams.backend.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @jakarta.validation.constraints.Email @Size(max = 254) String email,
        @NotBlank @Size(max = 128) String password) {
}
