package com.jpl.jhajjar.lams.backend.annuitant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jpl.jhajjar.lams.backend.api.dto.AnnuitantCreateRequest;
import com.jpl.jhajjar.lams.backend.api.dto.AnnuitantCreateRequest.NomineeRequest;
import com.jpl.jhajjar.lams.backend.api.dto.AnnuitantCreateResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.web.server.ResponseStatusException;

class AnnuitantServiceTest {

    private AnnuitantRepository repository;
    private AnnuitantService service;

    @BeforeEach
    void setUp() {
        repository = mock(AnnuitantRepository.class);
        service = new AnnuitantService(repository);
    }

    @Test
    void createsAnnuitantThenLandThenNominees() {
        NomineeRequest nominee = nominee(new BigDecimal("60"));
        AnnuitantCreateRequest request = request(List.of(nominee), null);
        when(repository.insertAnnuitant(request, 4321)).thenReturn(BigDecimal.valueOf(9876));
        when(repository.insertLand(request, 4321, BigDecimal.valueOf(9876))).thenReturn(true);
        when(repository.insertNominee(nominee, BigDecimal.valueOf(9876))).thenReturn(true);

        AnnuitantCreateResponse response = service.create(request, 4321);

        assertThat(response.annuitantCode()).isEqualTo(9876);
        assertThat(response.mappingId()).isEqualTo("2-17-35");
        assertThat(response.nomineeCount()).isEqualTo(1);
        assertThat(response.balicDetailsSaved()).isFalse();
        InOrder order = inOrder(repository);
        order.verify(repository).insertAnnuitant(request, 4321);
        order.verify(repository).insertLand(request, 4321, BigDecimal.valueOf(9876));
        order.verify(repository).insertNominee(nominee, BigDecimal.valueOf(9876));
    }

    @Test
    void rejectsTotalNomineeShareAboveLegacyLimitBeforeWriting() {
        AnnuitantCreateRequest request = request(
                List.of(nominee(new BigDecimal("60")), nominee(new BigDecimal("41"))),
                null);

        assertThatThrownBy(() -> service.create(request, 4321))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("cannot exceed 100 percent");

        verify(repository, org.mockito.Mockito.never()).insertAnnuitant(request, 4321);
    }

    private static AnnuitantCreateRequest request(
            List<NomineeRequest> nominees,
            AnnuitantCreateRequest.BalicDetailsRequest balicDetails) {
        return new AnnuitantCreateRequest(
                "Annuitant",
                "S/o",
                "Parent",
                LocalDate.of(1970, 1, 1),
                null,
                35,
                "Village",
                2,
                17,
                LocalDate.of(2010, 1, 1),
                "F-10",
                "APR-10",
                "K-10",
                LocalDate.of(2014, 1, 1),
                LocalDate.of(2014, 1, 1),
                BigDecimal.ONE,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                null,
                "1/1",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                nominees,
                balicDetails);
    }

    private static NomineeRequest nominee(BigDecimal share) {
        return new NomineeRequest(
                LocalDate.of(2020, 1, 1),
                "Nominee",
                "S/o",
                "Relative",
                LocalDate.of(1990, 1, 1),
                "Relation",
                share,
                "1/1",
                true,
                false,
                true);
    }
}
