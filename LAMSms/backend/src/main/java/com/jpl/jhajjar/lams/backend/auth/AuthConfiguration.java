package com.jpl.jhajjar.lams.backend.auth;

import com.jpl.jhajjar.lams.backend.config.DataSourceConfiguredCondition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Conditional;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration(proxyBeanMethods = false)
@Conditional(DataSourceConfiguredCondition.class)
public class AuthConfiguration {
    @Bean
    AuthRepository authRepository(JdbcTemplate jdbcTemplate) {
        return new AuthRepository(jdbcTemplate);
    }

    @Bean
    AuthService authService(
            AuthRepository repository,
            PasswordHasher passwordHasher,
            JwtService jwtService,
            AuthEmailService emailService,
            @Value("${lams.auth.refresh-token-days:30}") long refreshTokenDays,
            @Value("${lams.auth.action-token-minutes:60}") long actionTokenMinutes,
            @Value("${lams.auth.failed-attempt-limit:5}") int failedAttemptLimit,
            @Value("${lams.auth.lockout-minutes:15}") int lockoutMinutes) {
        return new AuthService(repository, passwordHasher, jwtService, emailService,
                refreshTokenDays, actionTokenMinutes, failedAttemptLimit, lockoutMinutes);
    }
}
