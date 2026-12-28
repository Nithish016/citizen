package com.groundtruth.controller;

import com.groundtruth.dto.ApiResponse;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.PilotEvaluationService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/pilot-evaluation")
@PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
public class PilotEvaluationController {

    private final PilotEvaluationService pilotEvaluationService;

    public PilotEvaluationController(PilotEvaluationService pilotEvaluationService) {
        this.pilotEvaluationService = pilotEvaluationService;
    }

    @GetMapping("/summary")
    public ApiResponse<Map<String, Object>> summary(
            @RequestParam(required = false) String cityId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @RequestParam(required = false) IssueCategory category,
            @RequestParam(required = false) String wardId,
            @RequestParam(required = false) IncidentStatus status,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(pilotEvaluationService.getEvaluationSummary(
                cityId, fromDate, toDate, category, wardId, status, caller));
    }

    @GetMapping("/export")
    public ApiResponse<Map<String, Object>> export(
            @RequestParam(required = false) String cityId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @RequestParam(required = false) IssueCategory category,
            @RequestParam(required = false) String wardId,
            @RequestParam(required = false) IncidentStatus status,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(pilotEvaluationService.exportEvaluationReport(
                cityId, fromDate, toDate, category, wardId, status, caller));
    }
}
