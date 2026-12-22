package com.jpl.jhajjar.lams.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import com.jpl.jhajjar.lams.backend.annuitant.AnnuitantService;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "lams.database.enabled=true",
        "spring.datasource.url=jdbc:sqlserver://localhost:1433;databaseName=lams",
        "spring.datasource.username=test-user",
        "spring.datasource.password=test-password"
})
class ConfiguredDataSourceTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private AnnuitantService annuitantService;

    @Test
    void configuredDatabaseUrlCreatesJdbcDataSourceWithoutConnecting() {
        assertThat(dataSource).isInstanceOf(HikariDataSource.class);
        assertThat(((HikariDataSource) dataSource).getJdbcUrl())
                .isEqualTo("jdbc:sqlserver://localhost:1433;databaseName=lams");
        assertThat(annuitantService).isNotNull();
    }
}
