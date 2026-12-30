package com.groundtruth.controller;

import com.groundtruth.dto.ApiResponse;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.CivicIntelligenceService;
import com.groundtruth.service.PredictiveDecisionSupportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class CivicIntelligenceController {

    private final CivicIntelligenceService intelligenceService;
    private final PredictiveDecisionSupportService decisionSupportService;

    public CivicIntelligenceController(CivicIntelligenceService intelligenceService,
                                       PredictiveDecisionSupportService decisionSupportService) {
        this.intelligenceService = intelligenceService;
        this.decisionSupportService = decisionSupportService;
    }

    @GetMapping("/admin/intelligence/overview")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> overview(
            @RequestParam(required = false) String cityId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @RequestParam(required = false) IssueCategory category,
            @RequestParam(required = false) String wardId,
            @RequestParam(required = false) IncidentStatus status,
            @AuthenticationPrincipal UserPrincipal caller) {
        Map<String, Object> out = new LinkedHashMap<>(
                intelligenceService.getIntelligenceOverview(cityId, fromDate, toDate, category, wardId, status, caller));
        out.put("resolutionTrends", decisionSupportService.getEvidenceBackedResolutionTrends(cityId, fromDate, toDate, caller));
        return ApiResponse.ok(out);
    }

    @GetMapping("/admin/intelligence/decision-support/{incidentId}")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> decisionSupport(
            @PathVariable String incidentId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(decisionSupportService.getDecisionSupport(incidentId, caller));
    }

    @GetMapping("/admin/intelligence/model-version")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> modelVersion() {
        return ApiResponse.ok(decisionSupportService.getModelVersionStatus());
    }

    @PostMapping("/admin/intelligence/model-version")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> updateModelVersion(
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal actor) {
        String modelVersion = body != null ? body.get("modelVersion") : "";
        String reason = body != null ? body.get("reason") : "";
        return ApiResponse.ok("Model version updated",
                decisionSupportService.updateOrRollbackModelVersion(modelVersion, reason, actor));
    }

    @GetMapping("/admin/intelligence/city-comparison")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> cityComparison(@AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(decisionSupportService.getCrossCityAggregatedTrends(caller));
    }

    @GetMapping("/admin/intelligence/hotspots")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> adminHotspots(
            @RequestParam(required = false) String cityId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(intelligenceService.getHotspots(cityId, category, severity, fromDate, toDate, false, caller));
    }

    @GetMapping("/public/cities/{cityId}/hotspots")
    public ApiResponse<Map<String, Object>> publicHotspots(
            @PathVariable String cityId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate) {
        return ApiResponse.ok(intelligenceService.getHotspots(cityId, category, severity, fromDate, toDate, true, null));
    }

    @GetMapping("/admin/intelligence/predictions")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> predictions(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(intelligenceService.getPredictiveAnalytics(cityId, caller));
    }

    @GetMapping("/admin/intelligence/model-evaluation")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> modelEvaluation(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(intelligenceService.getModelEvaluation(cityId, caller));
    }


    @GetMapping("/admin/intelligence/operations")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> operationsSnapshot(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(intelligenceService.getOperationalImpactSnapshot(cityId, caller));
    }

    @GetMapping("/admin/intelligence/export")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> exportReport(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(intelligenceService.exportIntelligenceReport(cityId, caller));
    }
}
