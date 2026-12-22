package com.jpl.jhajjar.lams.backend.annuitant;

import com.jpl.jhajjar.lams.backend.api.dto.AnnuitantCreateRequest;
import com.jpl.jhajjar.lams.backend.api.dto.AnnuitantReferenceDtos.AwardDate;
import com.jpl.jhajjar.lams.backend.api.dto.AnnuitantReferenceDtos.Village;
import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

public class AnnuitantRepository {

    private final JdbcTemplate jdbcTemplate;

    public AnnuitantRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Integer> findPhaseCodes() {
        return jdbcTemplate.execute((ConnectionCallback<List<Integer>>) connection -> {
            List<Integer> phaseCodes = new ArrayList<>();
            try (CallableStatement statement = connection.prepareCall("{call GetPhaseList}")) {
                boolean hasResultSet = statement.execute();
                int resultSetIndex = 0;
                while (hasResultSet || statement.getUpdateCount() != -1) {
                    if (hasResultSet) {
                        try (ResultSet resultSet = statement.getResultSet()) {
                            if (resultSetIndex == 1) {
                                while (resultSet.next()) {
                                    phaseCodes.add(resultSet.getInt("PHASE_CD"));
                                }
                            }
                        }
                        resultSetIndex++;
                    }
                    hasResultSet = statement.getMoreResults(Statement.CLOSE_CURRENT_RESULT);
                }
            }
            return phaseCodes;
        });
    }

    public List<Village> findVillages(Integer phaseCode) {
        if (phaseCode == null) {
            return queryVillages("GetVillageList", 0, statement -> {
            });
        }
        return queryVillages("getvillagenamefromphase", 1, statement -> statement.setInt(1, phaseCode));
    }

    public AwardDate findAwardDate(int villageCode, int phaseCode) {
        return callFirstRow(
                "GetAwardDate",
                2,
                statement -> {
                    statement.setInt(1, villageCode);
                    statement.setInt(2, phaseCode);
                },
                resultSet -> {
                    Date date = resultSet.getDate("AWARD_DT");
                    return date == null ? null : new AwardDate(date.toLocalDate());
                }).orElse(null);
    }

    public String findLastFileNumber(int phaseCode, int awardCode, int villageCode) {
        String mappingId = phaseCode + "-" + awardCode + "-" + villageCode;
        return callFirstRow(
                "GetLastFileName",
                1,
                statement -> statement.setString(1, mappingId),
                resultSet -> resultSet.getString("FILE_NO")).orElse("");
    }

    public BigDecimal insertAnnuitant(AnnuitantCreateRequest request, int employeeCode) {
        String fullName = legacyFullName(request.annuitantName(), request.relationType(), request.relationName());
        return callFirstRow(
                "InsertAddAnnuitant",
                14,
                statement -> {
                    statement.setBigDecimal(1, BigDecimal.valueOf(employeeCode));
                    statement.setString(2, request.annuitantName());
                    setDate(statement, 3, request.dateOfBirth());
                    statement.setInt(4, request.villageCode());
                    statement.setString(5, request.villageName());
                    setDate(statement, 6, request.expiryDate());
                    statement.setString(7, request.uidNumber());
                    statement.setString(8, request.panNumber());
                    statement.setString(9, request.addressLine1());
                    statement.setString(10, request.addressLine2());
                    statement.setString(11, request.addressLine3());
                    statement.setString(12, request.mobile());
                    statement.setString(13, fullName);
                    statement.setString(14, request.pin());
                },
                resultSet -> resultSet.getBigDecimal("ANNUANT_CD")).orElseThrow(
                () -> new IllegalStateException("InsertAddAnnuitant returned no annuitant code"));
    }

    public boolean insertLand(AnnuitantCreateRequest request, int employeeCode, BigDecimal annuitantCode) {
        String mappingId = mappingId(request.phaseCode(), request.awardCode(), request.villageCode());
        return callFirstRow(
                "InsertLandEntry",
                14,
                statement -> {
                    statement.setString(1, mappingId);
                    statement.setString(2, request.fileNumber());
                    statement.setString(3, request.khewatNumber());
                    statement.setString(4, request.aprNumber());
                    setDate(statement, 5, request.annuityDate());
                    statement.setBigDecimal(6, request.acres());
                    statement.setBigDecimal(7, request.kanal());
                    statement.setBigDecimal(8, request.marla());
                    statement.setBigDecimal(9, request.convertedMaria());
                    statement.setString(10, request.shareHolding());
                    statement.setBigDecimal(11, annuitantCode);
                    setDate(statement, 12, request.effectiveDate());
                    statement.setBigDecimal(13, BigDecimal.valueOf(employeeCode));
                    setDate(statement, 14, request.awardDate());
                },
                resultSet -> Boolean.TRUE).orElse(false);
    }

    public boolean insertNominee(
            AnnuitantCreateRequest.NomineeRequest nominee,
            BigDecimal annuitantCode) {
        String fullName = legacyFullName(nominee.nomineeName(), nominee.relationType(), nominee.relativeName());
        String documents = documentFlags(nominee);
        return callFirstRow(
                "InsertNomineeList",
                10,
                statement -> {
                    statement.setBigDecimal(1, annuitantCode);
                    setDate(statement, 2, nominee.effectiveDate());
                    statement.setString(3, nominee.nomineeName());
                    setDate(statement, 4, nominee.dateOfBirth());
                    statement.setString(5, nominee.relationType());
                    statement.setBigDecimal(6, nominee.sharePercent());
                    statement.setString(7, documents);
                    statement.setString(8, nominee.shareHolding());
                    statement.setString(9, fullName);
                    statement.setString(10, nominee.relationName());
                },
                resultSet -> Boolean.TRUE).orElse(false);
    }

    public boolean insertBalicDetails(AnnuitantCreateRequest request, BigDecimal annuitantCode) {
        AnnuitantCreateRequest.BalicDetailsRequest balic = request.balicDetails();
        return callFirstRow(
                "InsertBalicEntry",
                13,
                statement -> {
                    statement.setBigDecimal(1, annuitantCode);
                    setDate(statement, 2, request.dateOfBirth());
                    statement.setString(3, balic.policyHolderName());
                    statement.setString(4, balic.policyHolderNumber());
                    statement.setString(5, balic.policyHolderName());
                    statement.setString(6, balic.policyHolderNumber());
                    statement.setString(7, balic.bankAccountNumber());
                    statement.setString(8, balic.accountType());
                    statement.setString(9, balic.bankName());
                    statement.setString(10, balic.branchName());
                    statement.setString(11, balic.bankCity());
                    statement.setString(12, balic.ifscCode());
                    statement.setString(13, request.fileNumber());
                },
                resultSet -> Boolean.TRUE).orElse(false);
    }

    private List<Village> queryVillages(String procedure, int parameterCount, StatementBinder binder) {
        return callRows(
                procedure,
                parameterCount,
                binder,
                resultSet -> new Village(resultSet.getInt("VILLAGE_CD"), resultSet.getString("VILLAGE_NM")));
    }

    private <T> List<T> callRows(
            String procedure,
            int parameterCount,
            StatementBinder binder,
            ResultMapper<T> mapper) {
        return jdbcTemplate.execute((ConnectionCallback<List<T>>) connection -> {
            List<T> rows = new ArrayList<>();
            try (CallableStatement statement = prepare(connection, procedure, parameterCount, binder)) {
                boolean hasResultSet = statement.execute();
                while (hasResultSet || statement.getUpdateCount() != -1) {
                    if (hasResultSet) {
                        try (ResultSet resultSet = statement.getResultSet()) {
                            while (resultSet.next()) {
                                rows.add(mapper.map(resultSet));
                            }
                        }
                    }
                    hasResultSet = statement.getMoreResults(Statement.CLOSE_CURRENT_RESULT);
                }
            }
            return rows;
        });
    }

    private <T> Optional<T> callFirstRow(
            String procedure,
            int parameterCount,
            StatementBinder binder,
            ResultMapper<T> mapper) {
        return Optional.ofNullable(jdbcTemplate.execute((ConnectionCallback<T>) connection -> {
            try (CallableStatement statement = prepare(connection, procedure, parameterCount, binder)) {
                boolean hasResultSet = statement.execute();
                while (hasResultSet || statement.getUpdateCount() != -1) {
                    if (hasResultSet) {
                        try (ResultSet resultSet = statement.getResultSet()) {
                            if (resultSet.next()) {
                                return mapper.map(resultSet);
                            }
                        }
                    }
                    hasResultSet = statement.getMoreResults(Statement.CLOSE_CURRENT_RESULT);
                }
                return null;
            }
        }));
    }

    private CallableStatement prepare(
            Connection connection,
            String procedure,
            int parameterCount,
            StatementBinder binder) throws SQLException {
        String placeholders = IntStream.range(0, parameterCount)
                .mapToObj(index -> "?")
                .collect(Collectors.joining(","));
        CallableStatement statement = connection.prepareCall("{call " + procedure + "(" + placeholders + ")}");
        try {
            binder.bind(statement);
            return statement;
        } catch (SQLException | RuntimeException exception) {
            statement.close();
            throw exception;
        }
    }

    private static void setDate(CallableStatement statement, int index, LocalDate value) throws SQLException {
        statement.setDate(index, value == null ? null : Date.valueOf(value));
    }

    private static String mappingId(int phaseCode, int awardCode, int villageCode) {
        return phaseCode + "-" + awardCode + "-" + villageCode;
    }

    private static String legacyFullName(String name, String relationType, String relationName) {
        return valueOrEmpty(name) + " " + valueOrEmpty(relationType) + " " + valueOrEmpty(relationName);
    }

    private static String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String documentFlags(AnnuitantCreateRequest.NomineeRequest nominee) {
        StringBuilder flags = new StringBuilder();
        if (nominee.photoIdentitySubmitted()) {
            flags.append("1@");
        }
        if (nominee.mailingAddressSubmitted()) {
            flags.append("2@");
        }
        if (nominee.dateOfBirthDocumentSubmitted()) {
            flags.append("3@");
        }
        return flags.toString();
    }

    @FunctionalInterface
    private interface StatementBinder {
        void bind(CallableStatement statement) throws SQLException;
    }

    @FunctionalInterface
    private interface ResultMapper<T> {
        T map(ResultSet resultSet) throws SQLException;
    }
}
