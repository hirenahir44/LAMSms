package com.jpl.jhajjar.lams.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.jpl.jhajjar.lams.backend.annuitant.AnnuitantService;
import com.jpl.jhajjar.lams.backend.auth.AuthService;
import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

@SpringBootTest(properties = "spring.datasource.url=")
class DataSourceConfigurationTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void applicationStartsWithoutDatabaseAndDoesNotCreateADataSource() {
        assertThat(applicationContext.getBeansOfType(DataSource.class)).isEmpty();
        assertThat(applicationContext.getBeansOfType(AuthService.class)).isEmpty();
        assertThat(applicationContext.getBeansOfType(AnnuitantService.class)).isEmpty();
    }
}
