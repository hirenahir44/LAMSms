package com.jpl.jhajjar.lams.backend.annuitant;

import com.jpl.jhajjar.lams.backend.api.dto.AnnuitantCreateRequest;
import com.jpl.jhajjar.lams.backend.api.dto.AnnuitantCreateResponse;
import com.jpl.jhajjar.lams.backend.api.dto.AnnuitantReferenceDtos.AwardDate;
import com.jpl.jhajjar.lams.backend.api.dto.AnnuitantReferenceDtos.Village;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

public class AnnuitantService {

    private final AnnuitantRepository repository;

    public AnnuitantService(AnnuitantRepository repository) {
        this.repository = repository;
    }

    public List<Integer> findPhaseCodes() {
        return repository.findPhaseCodes();
    }

    public List<Village> findVillages(Integer phaseCode) {
        return repository.findVillages(phaseCode);
    }

    public AwardDate findAwardDate(int villageCode, int phaseCode) {
        return repository.findAwardDate(villageCode, phaseCode);
    }

    public String findLastFileNumber(int phaseCode, int awardCode, int villageCode) {
        return repository.findLastFileNumber(phaseCode, awardCode, villageCode);
    }

    @Transactional
    public AnnuitantCreateResponse create(AnnuitantCreateRequest request, int employeeCode) {
        validateNomineeShares(request.nominees());

        BigDecimal annuitantCode = repository.insertAnnuitant(request, employeeCode);
        boolean landSaved = repository.insertLand(request, employeeCode, annuitantCode);
        if (!landSaved) {
            throw new IllegalStateException("InsertLandEntry returned no result row");
        }

        List<AnnuitantCreateRequest.NomineeRequest> nominees =
                request.nominees() == null ? List.of() : request.nominees();
        for (AnnuitantCreateRequest.NomineeRequest nominee : nominees) {
            if (!repository.insertNominee(nominee, annuitantCode)) {
                throw new IllegalStateException("InsertNomineeList returned no result row");
            }
        }

        boolean balicSaved = false;
        if (request.balicDetails() != null && request.balicDetails().policyHolderNumber() != null) {
            balicSaved = repository.insertBalicDetails(request, annuitantCode);
            if (!balicSaved) {
                throw new IllegalStateException("InsertBalicEntry returned no result row");
            }
        }

        return new AnnuitantCreateResponse(
                annuitantCode.longValueExact(),
                request.phaseCode() + "-" + request.awardCode() + "-" + request.villageCode(),
                nominees.size(),
                balicSaved);
    }

    private static void validateNomineeShares(List<AnnuitantCreateRequest.NomineeRequest> nominees) {
        if (nominees == null) {
            return;
        }

        BigDecimal total = nominees.stream()
                .map(AnnuitantCreateRequest.NomineeRequest::sharePercent)
                .filter(value -> value != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The total nominee share cannot exceed 100 percent");
        }
    }
}
