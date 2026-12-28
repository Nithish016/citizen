package com.groundtruth.controller;

import com.groundtruth.dto.AiDtos;
import com.groundtruth.dto.ApiResponse;
import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.Evidence;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Report;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.AIAnalysisService;
import com.groundtruth.service.ReportService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {

    private final ReportService reportService;
    private final AIAnalysisService aiAnalysisService;

    public ReportController(ReportService reportService, AIAnalysisService aiAnalysisService) {
        this.reportService = reportService;
        this.aiAnalysisService = aiAnalysisService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Report>> submitReport(
            @RequestParam("category") IssueCategory category,
            @RequestParam("description") String description,
            @RequestParam(value = "addressLabel", required = false) String addressLabel,
            @RequestParam("lat") double lat,
            @RequestParam("lng") double lng,
            @RequestParam(value = "cityId", required = false) String cityId,
            @RequestParam("photo") MultipartFile photo,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (description == null || description.trim().length() < 15) {
            throw new IllegalArgumentException("Description must be at least 15 characters.");
        }
        Report created = reportService.submitReport(
                category, description, addressLabel, lat, lng, cityId, photo, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Report submitted", created));
    }

    @GetMapping("/my")
    public ApiResponse<Page<Report>> myReports(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        int clamped = Math.min(Math.max(size, 1), 100);
        return ApiResponse.ok(reportService.getMyReports(
                principal.getId(), status, PageRequest.of(Math.max(0, page), clamped)));
    }

    @GetMapping("/{id}")
    public ApiResponse<Report> getReport(@PathVariable String id,
                                         @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(reportService.getReportAuthorized(id, principal));
    }

    @PostMapping(value = "/{id}/evidence", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Evidence>> addEvidence(
            @PathVariable String id,
            @RequestParam("photo") MultipartFile photo,
            @RequestParam(value = "caption", required = false) String caption,
            @AuthenticationPrincipal UserPrincipal principal) {
        Evidence saved = reportService.addSupportingEvidence(id, photo, caption, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Supporting evidence uploaded", saved));
    }

    @PostMapping("/{id}/analyze")
    public ApiResponse<AiDtos.AIAnalysisResponse> analyzeReport(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal) {
        reportService.getReportAuthorized(id, principal);
        AIAnalysis analysis = aiAnalysisService.analyzeReport(id, null, principal);
        return ApiResponse.ok("AI analysis completed", aiAnalysisService.toDto(analysis));
    }

    @PostMapping("/{id}/analyze-async")
    public ResponseEntity<ApiResponse<String>> analyzeReportAsync(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal) {
        reportService.getReportAuthorized(id, principal);
        aiAnalysisService.analyzeReportAsync(id, principal);
        return ResponseEntity.accepted()
                .body(ApiResponse.ok("AI analysis queued", id));
    }

    @GetMapping("/{id}/ai-analysis")
    public ApiResponse<AiDtos.AIAnalysisResponse> getAiAnalysis(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal) {
        reportService.getReportAuthorized(id, principal);
        AIAnalysis analysis = aiAnalysisService.getLatestAnalysisForReport(id);
        return ApiResponse.ok(aiAnalysisService.toDto(analysis));
    }
}
