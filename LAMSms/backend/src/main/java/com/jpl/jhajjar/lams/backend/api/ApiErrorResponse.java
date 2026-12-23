package com.jpl.jhajjar.lams.backend.api;

import java.time.Instant;

public record ApiErrorResponse(int status, String error, String message, Instant timestamp) {
}
