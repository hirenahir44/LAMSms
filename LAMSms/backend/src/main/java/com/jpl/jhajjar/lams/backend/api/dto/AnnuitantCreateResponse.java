package com.jpl.jhajjar.lams.backend.api.dto;

public record AnnuitantCreateResponse(
        long annuitantCode,
        String mappingId,
        int nomineeCount,
        boolean balicDetailsSaved) {
}
