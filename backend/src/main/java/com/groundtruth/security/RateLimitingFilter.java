package com.groundtruth.security;

import com.groundtruth.config.AppProperties;
import com.groundtruth.service.MonitoringService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitingFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000L;
    private static final int MAX_BUCKET_ENTRIES = 2048;
    private final Map<String, Deque<Long>> requestBuckets = new ConcurrentHashMap<>();
    private final AppProperties appProperties;

    @Autowired(required = false)
    private MonitoringService monitoringService;

    public RateLimitingFilter(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        String method = request.getMethod();

        int limit = -1;
        String bucketScope = null;
        if ("POST".equalsIgnoreCase(method) && (path.equals("/api/v1/auth/login") || path.equals("/api/v1/auth/register"))) {
            limit = appProperties.getRateLimit().getAuthMaxPerMinute();
            bucketScope = "auth";
        } else if ("POST".equalsIgnoreCase(method) && path.equals("/api/v1/reports")) {
            limit = appProperties.getRateLimit().getReportMaxPerMinute();
            bucketScope = "report";
        } else if ("POST".equalsIgnoreCase(method) && path.startsWith("/api/v1/public/incidents/") && path.endsWith("/feedback")) {
            limit = appProperties.getRateLimit().getFeedbackMaxPerMinute();
            bucketScope = "feedback";
        } else if ("POST".equalsIgnoreCase(method) && path.equals("/api/v1/monitoring/client-event")) {
            limit = appProperties.getRateLimit().getFeedbackMaxPerMinute();
            bucketScope = "telemetry";
        } else if ("POST".equalsIgnoreCase(method) && path.startsWith("/api/v1/incidents/") && path.contains("/comments")) {
            limit = appProperties.getRateLimit().getFeedbackMaxPerMinute();
            bucketScope = "comments";
        }

        if (limit > 0 && bucketScope != null) {
            String key = bucketScope + ":" + extractClientIp(request);
            if (!tryAcquire(key, limit)) {
                if (monitoringService != null) {
                    monitoringService.recordRateLimitTriggered(bucketScope, path);
                }
                response.setStatus(429);
                response.setHeader("Retry-After", "60");
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.getWriter().write("{\"success\":false,\"message\":\"Rate limit exceeded. Please try again in a minute.\"}");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean tryAcquire(String key, int maxRequests) {
        long now = System.currentTimeMillis();
        if (requestBuckets.size() > MAX_BUCKET_ENTRIES) {
            pruneExpiredBuckets(now);
        }
        Deque<Long> timestamps = requestBuckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > WINDOW_MS) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }

    private void pruneExpiredBuckets(long now) {
        requestBuckets.entrySet().removeIf(entry -> {
            Deque<Long> q = entry.getValue();
            synchronized (q) {
                while (!q.isEmpty() && now - q.peekFirst() > WINDOW_MS) {
                    q.pollFirst();
                }
                return q.isEmpty();
            }
        });
    }

    private String extractClientIp(HttpServletRequest request) {
        if (appProperties.getRateLimit().isTrustForwardedHeaders()) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return forwarded.split(",")[0].trim();
            }
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
