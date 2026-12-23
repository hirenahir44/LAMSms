package com.jpl.jhajjar.lams.backend.api;

import com.jpl.jhajjar.lams.backend.annuitant.AnnuitantService;
import com.jpl.jhajjar.lams.backend.api.dto.AnnuitantCreateRequest;
import com.jpl.jhajjar.lams.backend.api.dto.AnnuitantCreateResponse;
import com.jpl.jhajjar.lams.backend.api.dto.AnnuitantReferenceDtos.AwardDate;
import com.jpl.jhajjar.lams.backend.api.dto.AnnuitantReferenceDtos.Village;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/annuitants")
@PreAuthorize("hasAnyRole('EMPLOYEE', 'ADMIN')")
public class AnnuitantController {

    private final ObjectProvider<AnnuitantService> serviceProvider;

    public AnnuitantController(ObjectProvider<AnnuitantService> serviceProvider) {
        this.serviceProvider = serviceProvider;
    }

    @GetMapping("/reference/phases")
    public List<Integer> phases(Principal principal) {
        requireAuthenticated(principal);
        return service().findPhaseCodes();
    }

    @GetMapping("/reference/villages")
    public List<Village> villages(
            @RequestParam(required = false) Integer phaseCode,
            Principal principal) {
        requireAuthenticated(principal);
        if (phaseCode != null && phaseCode <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "phaseCode must be positive");
        }
        return service().findVillages(phaseCode);
    }

    @GetMapping("/reference/award-date")
    public AwardDate awardDate(
            @RequestParam int phaseCode,
            @RequestParam int villageCode,
            Principal principal) {
        requireAuthenticated(principal);
        requirePositive(phaseCode, "phaseCode");
        requirePositive(villageCode, "villageCode");
        AwardDate awardDate = service().findAwardDate(villageCode, phaseCode);
        if (awardDate == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Award date not found");
        }
        return awardDate;
    }

    @GetMapping("/reference/last-file-number")
    public String lastFileNumber(
            @RequestParam int phaseCode,
            @RequestParam int awardCode,
            @RequestParam int villageCode,
            Principal principal) {
        requireAuthenticated(principal);
        requirePositive(phaseCode, "phaseCode");
        requirePositive(awardCode, "awardCode");
        requirePositive(villageCode, "villageCode");
        return service().findLastFileNumber(phaseCode, awardCode, villageCode);
    }

    @PostMapping
    public ResponseEntity<AnnuitantCreateResponse> create(
            @Valid @RequestBody AnnuitantCreateRequest request,
            Principal principal) {
        int employeeCode = requireEmployeeCode(principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(service().create(request, employeeCode));
    }

    private AnnuitantService service() {
        AnnuitantService service = serviceProvider.getIfAvailable();
        if (service == null) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Annuitant database is not configured");
        }
        return service;
    }

    private static int requireEmployeeCode(Principal principal) {
        requireAuthenticated(principal);
        try {
            int employeeCode = Integer.parseInt(principal.getName());
            if (employeeCode <= 0) {
                throw new NumberFormatException("Employee code must be positive");
            }
            return employeeCode;
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated principal must map to a numeric employee code");
        }
    }

    private static void requireAuthenticated(Principal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user required");
        }
    }

    private static void requirePositive(int value, String parameterName) {
        if (value <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    parameterName + " must be positive");
        }
    }
}
