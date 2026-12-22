package com.jpl.jhajjar.lams.backend.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AnnuitantCreateRequest(
        @NotBlank @Size(max = 100) String annuitantName,
        @Size(max = 40) String relationType,
        @NotBlank @Size(max = 100) String relationName,
        @NotNull LocalDate dateOfBirth,
        LocalDate expiryDate,
        @NotNull @Positive Integer villageCode,
        @NotBlank @Size(max = 40) String villageName,
        @NotNull @Positive Integer phaseCode,
        @NotNull @Positive Integer awardCode,
        @NotNull LocalDate awardDate,
        @NotBlank @Size(max = 50) String fileNumber,
        @NotBlank @Size(max = 50) String aprNumber,
        @NotBlank @Size(max = 50) String khewatNumber,
        LocalDate annuityDate,
        LocalDate effectiveDate,
        @NotNull BigDecimal acres,
        @NotNull BigDecimal kanal,
        @NotNull BigDecimal marla,
        BigDecimal convertedMaria,
        @NotBlank @Size(max = 30) String shareHolding,
        @Size(max = 150) String addressLine1,
        @Size(max = 150) String addressLine2,
        @Size(max = 150) String addressLine3,
        @Size(max = 20) String pin,
        @Size(max = 20) String uidNumber,
        @Size(max = 15) String panNumber,
        @Size(max = 13) String mobile,
        List<@NotNull @Valid NomineeRequest> nominees,
        @Valid BalicDetailsRequest balicDetails) {

    public record NomineeRequest(
            LocalDate effectiveDate,
            String nomineeName,
            String relationType,
            String relativeName,
            LocalDate dateOfBirth,
            String relationName,
            @DecimalMin("1") @DecimalMax("100") BigDecimal sharePercent,
            String shareHolding,
            boolean photoIdentitySubmitted,
            boolean mailingAddressSubmitted,
            boolean dateOfBirthDocumentSubmitted) {
    }

    public record BalicDetailsRequest(
            String policyHolderNumber,
            String policyHolderName,
            String bankAccountNumber,
            String accountType,
            String bankName,
            String branchName,
            String bankCity,
            String ifscCode) {
    }
}
