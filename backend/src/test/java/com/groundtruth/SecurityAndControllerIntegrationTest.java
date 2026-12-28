package com.groundtruth;

import com.groundtruth.config.AppProperties;
import com.groundtruth.config.SecurityConfig;
import com.groundtruth.controller.AdminAiController;
import com.groundtruth.controller.EvidenceController;
import com.groundtruth.controller.HealthController;
import com.groundtruth.controller.IncidentController;
import com.groundtruth.controller.MetaController;
import com.groundtruth.controller.ReportController;
import com.groundtruth.exception.AiProviderUnavailableException;
import com.groundtruth.exception.GlobalExceptionHandler;
import com.groundtruth.model.Evidence;
import com.groundtruth.model.Incident;
import com.groundtruth.model.Role;
import com.groundtruth.model.User;
import com.groundtruth.repository.AuditLogRepository;
import com.groundtruth.repository.DepartmentRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.repository.UserRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.CustomUserDetailsService;
import com.groundtruth.security.JwtAuthenticationFilter;
import com.groundtruth.security.JwtService;
import com.groundtruth.security.RateLimitingFilter;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.AIAnalysisService;
import com.groundtruth.service.AuditLogService;
import com.groundtruth.service.AuthorityReviewService;
import com.groundtruth.service.EvidenceFusionService;
import com.groundtruth.service.HealthService;
import com.groundtruth.service.IncidentService;
import com.groundtruth.service.ReportService;
import com.groundtruth.service.StorageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        HealthController.class,
        MetaController.class,
        ReportController.class,
        IncidentController.class,
        AdminAiController.class,
        EvidenceController.class
})
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RateLimitingFilter.class,
        CityAccessValidator.class,
        GlobalExceptionHandler.class
})
@EnableConfigurationProperties(AppProperties.class)
class SecurityAndControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean private CustomUserDetailsService customUserDetailsService;
    @MockitoBean private HealthService healthService;
    @MockitoBean private ReportService reportService;
    @MockitoBean private AIAnalysisService aiAnalysisService;
    @MockitoBean private IncidentService incidentService;
    @MockitoBean private EvidenceFusionService evidenceFusionService;
    @MockitoBean private AuthorityReviewService authorityReviewService;
    @MockitoBean private IncidentRepository incidentRepository;
    @MockitoBean private ReportRepository reportRepository;
    @MockitoBean private AuditLogRepository auditLogRepository;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private DepartmentRepository departmentRepository;
    @MockitoBean private AuditLogService auditLogService;
    @MockitoBean private EvidenceRepository evidenceRepository;
    @MockitoBean private StorageService storageService;

    private UserPrincipal principal(Role role, String cityId) {
        User u = new User();
        u.setId("u-" + role.name() + "-" + cityId);
        u.setFullName(role.name() + " User");
        u.setEmail(role.name().toLowerCase() + "@groundtruth.in");
        u.setRole(role);
        u.setCityId(cityId);
        return new UserPrincipal(u);
    }

    @Test
    void phase1HealthAndMetaIncludeSecurityHeaders() throws Exception {
        when(healthService.getSystemHealth()).thenReturn(Map.of(
                "status", "UP",
                "application", "GroundTruth AI"
        ));

        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.application").value("GroundTruth AI"));

        mockMvc.perform(get("/api/v1/meta/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.defaultCity.cityId").value("hyd-in"));
    }

    @Test
    void enforcesRoleAuthorizationAndBlocksCitizenEscalation() throws Exception {
        mockMvc.perform(post("/api/v1/incidents/inc-1/verify"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/incidents/inc-1/verify")
                        .with(SecurityMockMvcRequestPostProcessors.user(principal(Role.CITIZEN, "hyd-in"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/users")
                        .with(SecurityMockMvcRequestPostProcessors.user(principal(Role.REVIEWER, "hyd-in"))))
                .andExpect(status().isForbidden());

        Incident verified = new Incident();
        verified.setId("inc-1");
        verified.setVerified(true);
        when(authorityReviewService.verifyIncident(eq("inc-1"), any(), any())).thenReturn(verified);

        mockMvc.perform(post("/api/v1/incidents/inc-1/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verified\":true,\"note\":\"Confirmed on site\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(principal(Role.REVIEWER, "hyd-in"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verified").value(true));
    }

    @Test
    void enforcesCityIsolationAndPreventsPlatformAdminEscalation() throws Exception {
        // City admin from blr-in requesting hyd-in analytics -> 403 Forbidden
        mockMvc.perform(get("/api/v1/admin/ai/analytics?cityId=hyd-in")
                        .with(SecurityMockMvcRequestPostProcessors.user(principal(Role.CITY_ADMIN, "blr-in"))))
                .andExpect(status().isForbidden());

        // Platform admin requesting hyd-in analytics -> 200 OK
        when(authorityReviewService.getAiAnalytics("hyd-in"))
                .thenReturn(Map.of("summary", Map.of("totalAnalyses", 1)));
        mockMvc.perform(get("/api/v1/admin/ai/analytics?cityId=hyd-in")
                        .with(SecurityMockMvcRequestPostProcessors.user(principal(Role.PLATFORM_ADMIN, "hyd-in"))))
                .andExpect(status().isOk());

        // City admin cannot assign PLATFORM_ADMIN role -> 403
        User target = new User();
        target.setId("u-target");
        target.setCityId("hyd-in");
        target.setRole(Role.CITIZEN);
        when(userRepository.findById("u-target")).thenReturn(Optional.of(target));

        mockMvc.perform(patch("/api/v1/admin/users/u-target/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"PLATFORM_ADMIN\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(principal(Role.CITY_ADMIN, "hyd-in"))))
                .andExpect(status().isForbidden());

        // Cross-city incident verification denied -> 403
        when(authorityReviewService.verifyIncident(eq("hyd-inc"), any(), any()))
                .thenThrow(new AccessDeniedException("Cross-city access denied"));
        mockMvc.perform(post("/api/v1/incidents/hyd-inc/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verified\":true}")
                        .with(SecurityMockMvcRequestPostProcessors.user(principal(Role.REVIEWER, "blr-in"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void protectsPrivateOriginalEvidenceAndReturnsServiceUnavailableWhenAiDown() throws Exception {
        Evidence ev = new Evidence();
        ev.setId("ev-1");
        ev.setCityId("hyd-in");
        ev.setOriginalFilename("orig.jpg");
        when(evidenceRepository.findById("ev-1")).thenReturn(Optional.of(ev));

        mockMvc.perform(get("/api/v1/evidence/ev-1/original"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/evidence/ev-1/original")
                        .with(SecurityMockMvcRequestPostProcessors.user(principal(Role.CITIZEN, "hyd-in"))))
                .andExpect(status().isForbidden());

        when(aiAnalysisService.analyzeReport(eq("rep-1"), eq(null), any()))
                .thenThrow(new AiProviderUnavailableException("AI provider unavailable"));
        mockMvc.perform(post("/api/v1/reports/rep-1/analyze")
                        .with(SecurityMockMvcRequestPostProcessors.user(principal(Role.CITIZEN, "hyd-in"))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void preventsCrossCityExactCoordinateLeakAndSpoofedRateLimitBypass() throws Exception {
        when(incidentService.listIncidents(eq("blr-in"), any(), any(), any(), any(), any(), any(), any(), any(), eq(true), any()))
                .thenReturn(new PageImpl<>(List.of(Map.of("id", "blr-1", "approximateLocation", true)), PageRequest.of(0, 20), 1));

        // Hyderabad CITY_ADMIN requesting Bengaluru public list must receive approximateLocation=true
        mockMvc.perform(get("/api/v1/incidents?cityId=blr-in")
                        .with(SecurityMockMvcRequestPostProcessors.user(principal(Role.CITY_ADMIN, "hyd-in"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].approximateLocation").value(true));

        // Spoofed X-Forwarded-For must not bypass auth rate limit (default max 20/min)
        for (int i = 0; i < 20; i++) {
            mockMvc.perform(post("/api/v1/reports")
                    .header("X-Forwarded-For", "198.51.100." + i)
                    .with(SecurityMockMvcRequestPostProcessors.user(principal(Role.CITIZEN, "hyd-in"))))
                    .andExpect(status().is4xxClientError());
        }
        mockMvc.perform(post("/api/v1/reports")
                        .header("X-Forwarded-For", "198.51.100.99")
                        .with(SecurityMockMvcRequestPostProcessors.user(principal(Role.CITIZEN, "hyd-in"))))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void supportsBulkIncidentOperationWithAuthorizationAndAuditLogging() throws Exception {
        mockMvc.perform(post("/api/v1/admin/incidents/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"incidentIds\":[\"inc-1\"],\"action\":\"UPDATE_STATUS\",\"status\":\"UNDER_REVIEW\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(principal(Role.CITIZEN, "hyd-in"))))
                .andExpect(status().isForbidden());

        Incident updated = new Incident();
        updated.setId("inc-1");
        updated.setCityId("hyd-in");
        when(authorityReviewService.overrideReview(eq("inc-1"), any(), any())).thenReturn(updated);

        mockMvc.perform(post("/api/v1/admin/incidents/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"incidentIds\":[\"inc-1\"],\"action\":\"UPDATE_STATUS\",\"status\":\"UNDER_REVIEW\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(principal(Role.REVIEWER, "hyd-in"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.processedCount").value(1));
    }

    @Test
    void exposesLivenessReadinessAndFeatureFlagsSafely() throws Exception {
        mockMvc.perform(get("/api/v1/health/live"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        when(healthService.getReadiness())
                .thenReturn(Map.of("ready", false, "status", "NOT_READY"))
                .thenReturn(Map.of("ready", true, "status", "READY"));

        mockMvc.perform(get("/api/v1/health/ready"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("NOT_READY"));

        mockMvc.perform(get("/api/v1/health/ready"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"));

        mockMvc.perform(get("/api/v1/meta/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").exists())
                .andExpect(jsonPath("$.data.features.aiAnalysisEnabled").value(true));
    }
}
