package com.groundtruth.controller;

import com.groundtruth.dto.ApiResponse;
import com.groundtruth.model.AuditLog;
import com.groundtruth.model.CommunityFeedback;
import com.groundtruth.model.ImprovementTask;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.PilotCampaign;
import com.groundtruth.repository.CommunityFeedbackRepository;
import com.groundtruth.repository.PilotCampaignRepository;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.MonitoringService;
import com.groundtruth.service.PilotOperationsService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/v1")
public class PilotOperationsController {

    private static final Set<String> ALLOWED_FEEDBACK_TYPES = Set.of(
            "EXPERIENCE_RATING",
            "STATUS_UPDATE_FEEDBACK",
            "USABILITY_FEEDBACK",
            "INCORRECT_AI",
            "INCORRECT_LOCATION",
            "DUPLICATE_REPORT",
            "SUGGESTION",
            "INAPPROPRIATE_CONTENT"
    );

    private final PilotOperationsService pilotService;
    private final MonitoringService monitoringService;
    private final CommunityFeedbackRepository feedbackRepository;
    private final PilotCampaignRepository pilotRepository;

    public PilotOperationsController(PilotOperationsService pilotService,
                                     MonitoringService monitoringService,
                                     CommunityFeedbackRepository feedbackRepository,
                                     PilotCampaignRepository pilotRepository) {
        this.pilotService = pilotService;
        this.monitoringService = monitoringService;
        this.feedbackRepository = feedbackRepository;
        this.pilotRepository = pilotRepository;
    }

    // --- Public Pilot Registration Status & Safe Client Map Telemetry ---

    @GetMapping("/public/cities/{cityId}/pilot-status")
    public ApiResponse<Map<String, Object>> getPublicPilotStatus(@PathVariable String cityId) {
        List<PilotCampaign> campaigns = pilotRepository.findByCityIdOrderByCreatedAtDesc(cityId).stream()
                .filter(PilotCampaign::isActive)
                .toList();
        boolean registrationOpen = campaigns.isEmpty() || campaigns.stream().anyMatch(PilotCampaign::isRegistrationOpen);
        return ApiResponse.ok(Map.of(
                "cityId", cityId,
                "activeCampaignCount", campaigns.size(),
                "registrationOpen", registrationOpen
        ));
    }

    @PostMapping("/monitoring/client-event")
    public ResponseEntity<ApiResponse<String>> recordClientTelemetry(@RequestBody Map<String, String> payload) {
        String eventType = payload != null ? payload.getOrDefault("eventType", "").trim().toUpperCase() : "";
        if ("MAP_TILE_FAILURE".equals(eventType)) {
            monitoringService.recordMapTileFailure();
        } else if ("FRONTEND_RUNTIME_ERROR".equals(eventType)) {
            monitoringService.recordFrontendError(payload.get("route"), payload.get("errorName"));
        }
        return ResponseEntity.accepted().body(ApiResponse.ok("Recorded", eventType));
    }

    // --- Structured Citizen Feedback & DPDP Self-Service Account Erasure ---

    @PostMapping("/feedback")
    public ResponseEntity<ApiResponse<CommunityFeedback>> submitStructuredFeedback(
            @RequestBody Map<String, Object> payload,
            @AuthenticationPrincipal UserPrincipal principal) {
        String type = payload.get("feedbackType") != null
                ? payload.get("feedbackType").toString().trim().toUpperCase()
                : "SUGGESTION";
        if (!ALLOWED_FEEDBACK_TYPES.contains(type)) {
            throw new IllegalArgumentException("Unsupported feedbackType: " + type);
        }
        Integer rating = payload.get("rating") instanceof Number n ? n.intValue() : null;
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new IllegalArgumentException("Rating must be between 1 and 5.");
        }
        String comment = payload.get("comment") != null ? payload.get("comment").toString().trim() : "";
        if (comment.isBlank() && rating == null) {
            throw new IllegalArgumentException("Feedback comment or rating is required.");
        }

        CommunityFeedback fb = new CommunityFeedback();
        fb.setCityId(payload.get("cityId") != null && !payload.get("cityId").toString().isBlank()
                ? payload.get("cityId").toString().trim() : principal.getCityId());
        fb.setIncidentId(payload.get("incidentId") != null ? payload.get("incidentId").toString().trim() : null);
        fb.setReportId(payload.get("reportId") != null ? payload.get("reportId").toString().trim() : null);
        fb.setUserId(principal.getId());
        fb.setFeedbackType(type);
        fb.setRating(rating);
        fb.setResolvedToSatisfaction(Boolean.TRUE.equals(payload.get("resolvedToSatisfaction")));
        fb.setComment(comment.length() > 1000 ? comment.substring(0, 1000) : comment);
        fb.setAdminStatus("OPEN");
        return ResponseEntity.ok(ApiResponse.ok("Feedback submitted", feedbackRepository.save(fb)));
    }

    @GetMapping("/feedback/my")
    public ApiResponse<List<CommunityFeedback>> myFeedback(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(feedbackRepository.findByUserIdOrderByCreatedAtDesc(principal.getId()));
    }

    @DeleteMapping("/privacy/account")
    public ApiResponse<Map<String, Object>> deleteAndAnonymizeOwnAccount(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok("Account anonymized and deactivated", pilotService.anonymizeAndDeleteAccount(principal));
    }

    // --- Admin Pilot Campaigns & Evaluation ---

    @GetMapping("/admin/pilots")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<List<PilotCampaign>> listPilots(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(pilotService.listPilots(cityId, caller));
    }

    @PostMapping("/admin/pilots")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<PilotCampaign> createPilot(
            @RequestBody CreatePilotRequest req,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok("Pilot campaign created", pilotService.createPilot(
                req.cityId(),
                req.name(),
                req.description(),
                req.startDate(),
                req.endDate(),
                req.registrationOpen() == null || req.registrationOpen(),
                req.participatingWardIds(),
                req.invitedEmails(),
                req.assignedReviewerEmails(),
                caller
        ));
    }

    @PatchMapping("/admin/pilots/{id}")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<PilotCampaign> updatePilot(
            @PathVariable String id,
            @RequestBody UpdatePilotRequest req,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok("Pilot campaign updated", pilotService.updatePilot(
                id, req.registrationOpen(), req.active(), req.startDate(), req.endDate(),
                req.participatingWardIds(), req.invitedEmails(), req.assignedReviewerEmails(), caller));
    }

    @GetMapping("/admin/pilots/{id}/evaluation")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> pilotEvaluation(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(pilotService.buildPilotEvaluationReport(id, caller));
    }

    // --- Real-World Quality, Reviewer Analytics, Feedback Triage, Improvements & Monitoring ---

    @GetMapping("/admin/pilots/quality-metrics")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> reportQuality(
            @RequestParam(required = false) String cityId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @RequestParam(required = false) IssueCategory category,
            @RequestParam(required = false) String wardId,
            @RequestParam(required = false) IncidentStatus status,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(pilotService.getReportQualityMetrics(
                cityId, fromDate, toDate, category, wardId, status, caller));
    }

    @GetMapping("/admin/pilots/reviewer-analytics")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> reviewerAnalytics(
            @RequestParam(required = false) String cityId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @RequestParam(required = false) IssueCategory category,
            @RequestParam(required = false) String wardId,
            @RequestParam(required = false) IncidentStatus status,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(pilotService.getReviewerAnalytics(
                cityId, fromDate, toDate, category, wardId, status, caller));
    }

    @GetMapping("/admin/feedback")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<List<CommunityFeedback>> listAdminFeedback(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(pilotService.listCityFeedback(cityId, caller));
    }

    @PatchMapping("/admin/feedback/{id}/respond")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<CommunityFeedback> respondFeedback(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok("Feedback updated", pilotService.respondToFeedback(
                id, body.get("adminStatus"), body.get("adminResponse"), caller));
    }

    @GetMapping("/admin/improvements")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<List<ImprovementTask>> listImprovements(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(pilotService.listImprovements(cityId, caller));
    }

    @PostMapping("/admin/improvements")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<ImprovementTask> createImprovement(
            @RequestBody ImprovementRequest req,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok("Improvement logged", pilotService.createImprovement(
                req.cityId(), req.sourceFeedbackId(), req.title(), req.description(),
                req.itemType(), req.priority(), req.assignedOwner(), caller));
    }

    @PatchMapping("/admin/improvements/{id}")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<ImprovementTask> updateImprovement(
            @PathVariable String id,
            @RequestBody UpdateImprovementRequest req,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok("Improvement updated", pilotService.updateImprovement(
                id, req.status(), req.priority(), req.assignedOwner(), req.note(), caller));
    }

    @GetMapping("/admin/monitoring")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> monitoringSnapshot() {
        return ApiResponse.ok(monitoringService.getSnapshot());
    }

    @GetMapping("/admin/data/export")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> exportAnonymizedData(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(pilotService.exportAnonymizedCityData(cityId, caller));
    }

    @PostMapping("/admin/data/backup-verification")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<AuditLog> verifyBackup(
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok("Backup check recorded", pilotService.recordBackupVerification(
                body.get("cityId"), body.get("provider"), body.get("snapshotReference"), caller));
    }

    public record CreatePilotRequest(
            String cityId,
            String name,
            String description,
            Instant startDate,
            Instant endDate,
            Boolean registrationOpen,
            List<String> participatingWardIds,
            List<String> invitedEmails,
            List<String> assignedReviewerEmails
    ) {}

    public record UpdatePilotRequest(
            Boolean registrationOpen,
            Boolean active,
            Instant startDate,
            Instant endDate,
            List<String> participatingWardIds,
            List<String> invitedEmails,
            List<String> assignedReviewerEmails
    ) {}

    public record ImprovementRequest(
            String cityId,
            String sourceFeedbackId,
            String title,
            String description,
            String itemType,
            String priority,
            String assignedOwner
    ) {}

    public record UpdateImprovementRequest(
            String status,
            String priority,
            String assignedOwner,
            String note
    ) {}
}
