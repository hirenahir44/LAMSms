package com.jpl.jhajjar.lams.backend.annuitant;

import com.jpl.jhajjar.lams.backend.config.DataSourceConfiguredCondition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration(proxyBeanMethods = false)
@Conditional(DataSourceConfiguredCondition.class)
public class AnnuitantConfiguration {

    @Bean
    AnnuitantRepository annuitantRepository(JdbcTemplate jdbcTemplate) {
        return new AnnuitantRepository(jdbcTemplate);
    }

    @Bean
    AnnuitantService annuitantService(AnnuitantRepository repository) {
        return new AnnuitantService(repository);
    }
}
