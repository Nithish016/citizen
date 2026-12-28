package com.groundtruth.service;

import com.groundtruth.config.AppProperties;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class HealthService {

    private final JdbcTemplate jdbcTemplate;
    private final Environment environment;
    private final AppProperties appProperties;

    public HealthService(JdbcTemplate jdbcTemplate,
                         Environment environment,
                         AppProperties appProperties) {
        this.jdbcTemplate = jdbcTemplate;
        this.environment = environment;
        this.appProperties = appProperties;
    }

    public Map<String, Object> getSystemHealth() {
        String dbUrl = environment.getProperty("app.db-url-provided", "");
        String appEnv = environment.getProperty("app.env", "dev");
        boolean requiresExternalDb = "prod".equalsIgnoreCase(appEnv) || "staging".equalsIgnoreCase(appEnv);
        boolean dbConfigured = !dbUrl.isBlank() || !requiresExternalDb;

        Map<String, Object> dbStatus = new LinkedHashMap<>();
        dbStatus.put("configured", dbConfigured);
        dbStatus.put("provider", dbUrl.startsWith("jdbc:postgresql://")
                ? "Supabase PostgreSQL"
                : "Local PostgreSQL-Mode (H2)");

        if (!dbConfigured) {
            dbStatus.put("status", "NOT_CONFIGURED");
            dbStatus.put("detail", "Set DATABASE_URL to connect to Supabase PostgreSQL.");
        } else {
            try {
                Integer ok = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
                boolean connected = ok != null && ok == 1;
                dbStatus.put("status", connected ? "CONNECTED" : "DEGRADED");
                String dbName = "groundtruth_ai";
                DataSource ds = jdbcTemplate.getDataSource();
                if (ds != null) {
                    try (Connection conn = ds.getConnection()) {
                        String catalog = conn.getCatalog();
                        if (catalog != null && !catalog.isBlank()) {
                            dbName = catalog;
                        }
                        String product = conn.getMetaData().getDatabaseProductName();
                        if (product != null && product.toLowerCase().contains("postgres")) {
                            dbStatus.put("provider", "Supabase PostgreSQL");
                        }
                    }
                }
                dbStatus.put("database", dbName);
            } catch (Exception ex) {
                dbStatus.put("status", "UNREACHABLE");
                dbStatus.put("detail", ex.getClass().getSimpleName());
            }
        }

        Map<String, Object> integrations = new LinkedHashMap<>();
        integrations.put("ai", Map.of(
                "provider", appProperties.getAi().getProvider(),
                "configured", appProperties.getAi().isConfigured()
        ));
        integrations.put("storage", Map.of(
                "provider", appProperties.getStorage().getProvider(),
                "configured", appProperties.getStorage().isConfigured()
        ));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("status", "UP");
        payload.put("application", "GroundTruth AI");
        payload.put("version", appProperties.getReleaseVersion());
        payload.put("environment", environment.getProperty("app.env", "dev"));
        payload.put("maintenanceMode", appProperties.isMaintenanceMode());
        payload.put("defaultCity", appProperties.getCity().getDefaultName());
        payload.put("database", dbStatus);
        payload.put("integrations", integrations);
        payload.put("timestamp", Instant.now().toString());
        return payload;
    }

    public Map<String, Object> getReadiness() {
        Map<String, Object> health = getSystemHealth();
        @SuppressWarnings("unchecked")
        Map<String, Object> db = (Map<String, Object>) health.get("database");
        String dbState = String.valueOf(db.getOrDefault("status", "NOT_CONFIGURED"));
        String appEnv = environment.getProperty("app.env", "dev");
        boolean requiresLiveDb = "prod".equalsIgnoreCase(appEnv) || "staging".equalsIgnoreCase(appEnv)
                || Boolean.TRUE.equals(db.get("configured"));
        boolean dbReady = !requiresLiveDb || "CONNECTED".equals(dbState);
        boolean ready = !appProperties.isMaintenanceMode() && dbReady;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ready", ready);
        out.put("status", ready ? "READY" : "NOT_READY");
        out.put("maintenanceMode", appProperties.isMaintenanceMode());
        out.put("databaseStatus", dbState);
        out.put("version", appProperties.getReleaseVersion());
        out.put("timestamp", Instant.now().toString());
        return out;
    }
}
