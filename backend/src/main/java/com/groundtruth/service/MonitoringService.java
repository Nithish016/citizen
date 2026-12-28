package com.groundtruth.service;

import com.groundtruth.config.AppProperties;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Operational telemetry monitor. Never stores passwords, tokens, or citizen PII.
 */
@Service
public class MonitoringService {

    private static final int MAX_RECENT_EVENTS = 50;

    private final AppProperties appProperties;
    private final Environment environment;

    private final AtomicLong apiErrorCount = new AtomicLong(0);
    private final AtomicLong server5xxCount = new AtomicLong(0);
    private final AtomicLong aiFailureCount = new AtomicLong(0);
    private final AtomicLong aiSuccessCount = new AtomicLong(0);
    private final AtomicLong uploadFailureCount = new AtomicLong(0);
    private final AtomicLong uploadSuccessCount = new AtomicLong(0);
    private final AtomicLong mapTileFailureCount = new AtomicLong(0);
    private final AtomicLong frontendErrorCount = new AtomicLong(0);
    private final AtomicLong totalRequestCount = new AtomicLong(0);
    private final AtomicLong totalLatencyMs = new AtomicLong(0);
    private final AtomicLong slowRequestCount = new AtomicLong(0);
    private final AtomicLong notificationSentCount = new AtomicLong(0);
    private final AtomicLong notificationFailureCount = new AtomicLong(0);
    private final AtomicLong authFailureCount = new AtomicLong(0);
    private final AtomicLong rateLimitHitCount = new AtomicLong(0);
    private final AtomicLong suspiciousRequestCount = new AtomicLong(0);
    private final AtomicLong uploadRejectionCount = new AtomicLong(0);

    private final Deque<Map<String, Object>> recentErrorEvents = new ArrayDeque<>();

    public MonitoringService(AppProperties appProperties, Environment environment) {
        this.appProperties = appProperties;
        this.environment = environment;
    }

    public void recordApiError(int statusCode, String sanitizedPath) {
        apiErrorCount.incrementAndGet();
        if (statusCode >= 500) {
            server5xxCount.incrementAndGet();
        }
        recordEvent("API_ERROR", statusCode + " on " + sanitizePath(sanitizedPath));
    }

    public void recordAiOutcome(boolean success) {
        if (success) {
            aiSuccessCount.incrementAndGet();
        } else {
            aiFailureCount.incrementAndGet();
            recordEvent("AI_FAILURE", "AI classification returned failure or unavailable state");
        }
    }

    public void recordUploadOutcome(boolean success) {
        if (success) {
            uploadSuccessCount.incrementAndGet();
        } else {
            uploadFailureCount.incrementAndGet();
            recordEvent("UPLOAD_FAILURE", "Evidence image upload failed validation or storage");
        }
    }

    public void recordMapTileFailure() {
        mapTileFailureCount.incrementAndGet();
        recordEvent("MAP_TILE_FAILURE", "Client reported map tile load failure");
    }

    public void recordFrontendError(String route, String errorName) {
        frontendErrorCount.incrementAndGet();
        String safeRoute = sanitizePath(route);
        String safeErr = errorName != null ? errorName.replaceAll("[^a-zA-Z0-9_.: -]", "") : "RuntimeError";
        if (safeErr.length() > 80) safeErr = safeErr.substring(0, 80);
        recordEvent("FRONTEND_RUNTIME_ERROR", safeErr + " at " + safeRoute);
    }

    public void recordResponseTime(String sanitizedPath, long durationMs) {
        totalRequestCount.incrementAndGet();
        totalLatencyMs.addAndGet(Math.max(0L, durationMs));
        if (durationMs > 1000L) {
            slowRequestCount.incrementAndGet();
            recordEvent("SLOW_REQUEST", durationMs + "ms on " + sanitizePath(sanitizedPath));
        }
    }

    public void recordNotificationOutcome(boolean success) {
        if (success) {
            notificationSentCount.incrementAndGet();
        } else {
            notificationFailureCount.incrementAndGet();
            recordEvent("NOTIFICATION_FAILURE", "Notification persistence failed");
        }
    }

    public void recordAuthFailure() {
        authFailureCount.incrementAndGet();
        recordEvent("AUTH_FAILURE", "Authentication attempt rejected (credentials anonymized)");
    }

    public void recordRateLimitTriggered(String scope, String sanitizedPath) {
        rateLimitHitCount.incrementAndGet();
        recordEvent("RATE_LIMIT_TRIGGERED", "Scope=" + scope + " path=" + sanitizePath(sanitizedPath));
    }

    public void recordSuspiciousRequest(String reason) {
        suspiciousRequestCount.incrementAndGet();
        String safe = reason != null ? reason.replaceAll("[^A-Za-z0-9_.-]", "") : "SUSPICIOUS";
        recordEvent("SUSPICIOUS_REQUEST", safe);
    }

    public void recordUploadRejection(String reason) {
        uploadFailureCount.incrementAndGet();
        uploadRejectionCount.incrementAndGet();
        String safe = reason != null ? reason.replaceAll("[^A-Za-z0-9_.-]", "") : "UPLOAD_REJECTED";
        recordEvent("UPLOAD_REJECTED", safe);
    }

    private void recordEvent(String type, String summary) {
        synchronized (recentErrorEvents) {
            if (recentErrorEvents.size() >= MAX_RECENT_EVENTS) {
                recentErrorEvents.pollFirst();
            }
            recentErrorEvents.addLast(Map.of(
                    "type", type,
                    "summary", summary,
                    "timestamp", Instant.now().toString()
            ));
        }
    }

    private String sanitizePath(String path) {
        if (path == null || path.isBlank()) return "/";
        int q = path.indexOf('?');
        return q >= 0 ? path.substring(0, q) : path;
    }

    public Map<String, Object> getSnapshot() {
        String dbUrl = environment.getProperty("app.db-url-provided", "");
        String appEnv = environment.getProperty("app.env", "dev");
        boolean requiresExternalDb = "prod".equalsIgnoreCase(appEnv) || "staging".equalsIgnoreCase(appEnv);
        boolean dbConfigured = !dbUrl.isBlank() || !requiresExternalDb;
        long uptimeMs = ManagementFactory.getRuntimeMXBean().getUptime();

        List<Map<String, Object>> alerts = new ArrayList<>();
        if (!dbConfigured) {
            alerts.add(Map.of(
                    "code", "DATABASE_NOT_CONFIGURED",
                    "severity", "HIGH",
                    "message", "DATABASE_URL (Supabase PostgreSQL) is not configured in the current environment."
            ));
        }
        if (!appProperties.getAi().isConfigured()) {
            alerts.add(Map.of(
                    "code", "AI_PROVIDER_PLACEHOLDER",
                    "severity", "MEDIUM",
                    "message", "AI provider is running in placeholder mode until AI_API_KEY is set."
            ));
        }
        if (aiFailureCount.get() > 0) {
            alerts.add(Map.of(
                    "code", "AI_PROVIDER_FAILURES",
                    "severity", "HIGH",
                    "message", aiFailureCount.get() + " AI analysis failures observed since boot."
            ));
        }
        if (server5xxCount.get() > 0) {
            alerts.add(Map.of(
                    "code", "API_5XX_ERRORS",
                    "severity", "CRITICAL",
                    "message", server5xxCount.get() + " HTTP 5xx server errors recorded."
            ));
        }
        if (uploadFailureCount.get() > 0) {
            alerts.add(Map.of(
                    "code", "UPLOAD_FAILURES_DETECTED",
                    "severity", "MEDIUM",
                    "message", uploadFailureCount.get() + " evidence upload failures recorded."
            ));
        }
        if (mapTileFailureCount.get() > 5) {
            alerts.add(Map.of(
                    "code", "MAP_TILE_FAILURES",
                    "severity", "HIGH",
                    "message", mapTileFailureCount.get() + " map tile failures reported by clients."
            ));
        }
        if (authFailureCount.get() >= 5) {
            alerts.add(Map.of(
                    "code", "AUTH_FAILURES_SPIKE",
                    "severity", "HIGH",
                    "message", authFailureCount.get() + " failed authentication attempts recorded."
            ));
        }
        if (rateLimitHitCount.get() > 0 || suspiciousRequestCount.get() > 0) {
            alerts.add(Map.of(
                    "code", "SECURITY_THROTTLE_TRIGGERED",
                    "severity", "MEDIUM",
                    "message", rateLimitHitCount.get() + " rate-limit blocks and "
                            + suspiciousRequestCount.get() + " suspicious security events recorded."
            ));
        }

        List<Map<String, Object>> eventsCopy;
        synchronized (recentErrorEvents) {
            eventsCopy = new ArrayList<>(recentErrorEvents);
        }

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("uptimeMs", uptimeMs);
        snapshot.put("databaseConfigured", dbConfigured);
        snapshot.put("databaseStatus", dbConfigured ? "CONFIGURED" : "NOT_CONFIGURED");
        snapshot.put("aiProvider", appProperties.getAi().getProvider());
        snapshot.put("aiConfigured", appProperties.getAi().isConfigured());
        snapshot.put("storageProvider", appProperties.getStorage().getProvider());
        snapshot.put("storageConfigured", appProperties.getStorage().isConfigured());
        long reqTotal = totalRequestCount.get();
        double avgLatency = reqTotal > 0 ? Math.round((totalLatencyMs.get() * 10.0) / reqTotal) / 10.0 : 0.0;

        snapshot.put("metrics", Map.ofEntries(
                Map.entry("apiErrorCount", apiErrorCount.get()),
                Map.entry("server5xxCount", server5xxCount.get()),
                Map.entry("aiSuccessCount", aiSuccessCount.get()),
                Map.entry("aiFailureCount", aiFailureCount.get()),
                Map.entry("uploadSuccessCount", uploadSuccessCount.get()),
                Map.entry("uploadFailureCount", uploadFailureCount.get()),
                Map.entry("mapTileFailureCount", mapTileFailureCount.get()),
                Map.entry("frontendErrorCount", frontendErrorCount.get()),
                Map.entry("notificationSentCount", notificationSentCount.get()),
                Map.entry("notificationFailureCount", notificationFailureCount.get()),
                Map.entry("authFailureCount", authFailureCount.get()),
                Map.entry("rateLimitHitCount", rateLimitHitCount.get()),
                Map.entry("suspiciousRequestCount", suspiciousRequestCount.get()),
                Map.entry("uploadRejectionCount", uploadRejectionCount.get()),
                Map.entry("totalRequestCount", reqTotal),
                Map.entry("slowRequestCount", slowRequestCount.get()),
                Map.entry("averageResponseTimeMs", avgLatency)
        ));
        snapshot.put("alerts", alerts);
        snapshot.put("recentEvents", eventsCopy);
        snapshot.put("checkedAt", Instant.now().toString());
        return snapshot;
    }
}
