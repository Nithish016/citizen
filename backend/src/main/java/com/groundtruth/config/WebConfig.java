package com.groundtruth.config;

import com.groundtruth.service.MonitoringService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AppProperties appProperties;

    @Autowired(required = false)
    private MonitoringService monitoringService;

    public WebConfig(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            private static final String START_ATTR = "gt_req_start_ns";

            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
                request.setAttribute(START_ATTR, System.nanoTime());
                String path = request.getRequestURI();
                if (appProperties != null && appProperties.isMaintenanceMode()
                        && !"GET".equalsIgnoreCase(request.getMethod())
                        && !path.startsWith("/api/v1/health")
                        && !path.startsWith("/api/v1/admin")
                        && !path.startsWith("/api/v1/auth")) {
                    response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                    response.setHeader("Retry-After", "300");
                    response.setContentType("application/json");
                    response.getWriter().write("{\"success\":false,\"maintenance\":true,\"message\":\"Platform is undergoing scheduled maintenance.\"}");
                    return false;
                }
                return true;
            }

            @Override
            public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
                Object startObj = request.getAttribute(START_ATTR);
                if (monitoringService != null && startObj instanceof Long startNs) {
                    long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
                    monitoringService.recordResponseTime(request.getRequestURI(), elapsedMs);
                }
            }
        }).addPathPatterns("/api/v1/**");
    }
}
