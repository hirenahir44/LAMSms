package com.jpl.jhajjar.lams.backend.api.dto;

import java.time.LocalDate;

public final class AnnuitantReferenceDtos {

    private AnnuitantReferenceDtos() {
    }

    public record Village(int villageCode, String villageName) {
    }

    public record AwardDate(LocalDate awardDate) {
    }
}
