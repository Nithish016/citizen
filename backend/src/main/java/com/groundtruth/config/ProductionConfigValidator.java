package com.groundtruth.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Profile({"prod", "staging"})
public class ProductionConfigValidator implements InitializingBean {

    private static final String DEV_FALLBACK_MARKER = "DEV_ONLY_FALLBACK_SECRET";

    private final AppProperties appProperties;
    private final Environment environment;

    public ProductionConfigValidator(AppProperties appProperties, Environment environment) {
        this.appProperties = appProperties;
        this.environment = environment;
    }

    @Override
    public void afterPropertiesSet() {
        validate();
    }

    public void validate() {
        String dbUrl = environment.getProperty("app.db-url-provided", "");
        if (dbUrl.isBlank() || !dbUrl.startsWith("jdbc:postgresql://")) {
            throw new IllegalStateException("Production startup blocked: valid Supabase PostgreSQL DATABASE_URL (jdbc:postgresql://...) is required.");
        }

        String jwtSecret = appProperties.getJwt().getSecret();
        if (jwtSecret == null || jwtSecret.length() < 32 || jwtSecret.contains(DEV_FALLBACK_MARKER)) {
            throw new IllegalStateException("Production startup blocked: strong JWT_SECRET (>= 32 chars) is required.");
        }

        List<String> origins = appProperties.getCors().getAllowedOrigins();
        if (origins == null || origins.isEmpty() || origins.stream().anyMatch(o -> o.contains("*"))) {
            throw new IllegalStateException("Production startup blocked: explicit non-wildcard CORS_ALLOWED_ORIGINS required.");
        }
    }
}
