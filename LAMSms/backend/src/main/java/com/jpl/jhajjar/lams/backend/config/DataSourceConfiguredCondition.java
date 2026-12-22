package com.jpl.jhajjar.lams.backend.config;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;

public class DataSourceConfiguredCondition implements Condition {

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        Environment environment = context.getEnvironment();
        String url = environment.getProperty("spring.datasource.url");
        return environment.getProperty("lams.database.enabled", Boolean.class, false)
                && url != null
                && !url.isBlank();
    }
}
