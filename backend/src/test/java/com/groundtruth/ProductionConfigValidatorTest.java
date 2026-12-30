package com.groundtruth;

import com.groundtruth.config.AppProperties;
import com.groundtruth.config.ProductionConfigValidator;
import com.groundtruth.service.HealthService;
import com.groundtruth.service.MonitoringService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ProductionConfigValidatorTest {

    @Test
    void rejectsMissingDatabaseUrlOrWeakJwtOrWildcardCorsInProd() {
        AppProperties props = new AppProperties();
        props.getJwt().setSecret("DEV_ONLY_FALLBACK_SECRET_CHANGE_IN_PRODUCTION_256_BIT_KEY");
        props.getCors().setAllowedOrigins(List.of("https://groundtruth-ai-web.onrender.com"));

        MockEnvironment env = new MockEnvironment()
                .withProperty("app.db-url-provided", "");

        ProductionConfigValidator missingDb = new ProductionConfigValidator(props, env);
        assertThrows(IllegalStateException.class, missingDb::validate);

        env.setProperty("app.db-url-provided", "jdbc:postgresql://groundtruth-pg-example.aivencloud.com:12345/defaultdb?sslmode=require");
        ProductionConfigValidator weakJwt = new ProductionConfigValidator(props, env);
        assertThrows(IllegalStateException.class, weakJwt::validate);

        props.getJwt().setSecret("aVeryStrongProductionRandomBase64SecretKeyExceeding32Chars!");
        props.getCors().setAllowedOrigins(List.of("*"));
        ProductionConfigValidator wildcardCors = new ProductionConfigValidator(props, env);
        assertThrows(IllegalStateException.class, wildcardCors::validate);
    }

    @Test
    void acceptsValidProductionConfiguration() {
        AppProperties props = new AppProperties();
        props.getJwt().setSecret("aVeryStrongProductionRandomBase64SecretKeyExceeding32Chars!");
        props.getCors().setAllowedOrigins(List.of("https://groundtruth-ai-web.onrender.com"));

        MockEnvironment env = new MockEnvironment()
                .withProperty("app.db-url-provided", "jdbc:postgresql://groundtruth-pg-example.aivencloud.com:12345/defaultdb?sslmode=require");

        ProductionConfigValidator validator = new ProductionConfigValidator(props, env);
        assertDoesNotThrow(validator::validate);
    }

    @Test
    void recordsLatencyAndFrontendErrorsWithoutPiiAndGatesStagingReadinessOnDb() {
        AppProperties props = new AppProperties();
        MockEnvironment stagingEnv = new MockEnvironment()
                .withProperty("app.env", "staging")
                .withProperty("app.db-url-provided", "");

        MonitoringService monitoring = new MonitoringService(props, stagingEnv);
        monitoring.recordResponseTime("/api/v1/incidents?token=secret123", 1200);
        monitoring.recordFrontendError("/citizen/report?phone=9999999999", "TypeError");

        Map<String, Object> snap = monitoring.getSnapshot();
        assertFalse(snap.toString().contains("secret123"));
        assertFalse(snap.toString().contains("9999999999"));
        @SuppressWarnings("unchecked")
        Map<String, Object> metrics = (Map<String, Object>) snap.get("metrics");
        assertEquals(1L, metrics.get("slowRequestCount"));
        assertEquals(1L, metrics.get("frontendErrorCount"));

        HealthService healthService = new HealthService(Mockito.mock(JdbcTemplate.class), stagingEnv, props);
        Map<String, Object> readiness = healthService.getReadiness();
        assertEquals(false, readiness.get("ready"));
        assertEquals("NOT_READY", readiness.get("status"));
    }
}
