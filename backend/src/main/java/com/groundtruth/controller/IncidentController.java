package com.groundtruth.controller;

import com.groundtruth.config.AppProperties;
import com.groundtruth.dto.ApiResponse;
import com.groundtruth.dto.ReviewDtos;
import com.groundtruth.model.DuplicateSuggestion;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Role;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.AuthorityReviewService;
import com.groundtruth.service.EvidenceFusionService;
import com.groundtruth.service.IncidentService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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

@RestController
@RequestMapping("/api/v1/incidents")
public class IncidentController {

    private final IncidentService incidentService;
    private final EvidenceFusionService evidenceFusionService;
    private final AuthorityReviewService authorityReviewService;
    private final AppProperties appProperties;

    @Autowired(required = false)
    private Environment environment;

    public IncidentController(IncidentService incidentService,
                              EvidenceFusionService evidenceFusionService,
                              AuthorityReviewService authorityReviewService,
                              AppProperties appProperties) {
        this.incidentService = incidentService;
        this.evidenceFusionService = evidenceFusionService;
        this.authorityReviewService = authorityReviewService;
        this.appProperties = appProperties;
    }

    private boolean isDatabaseUnconfiguredInDev() {
        if (environment == null) return false;
        String appEnv = environment.getProperty("app.env", "dev");
        return ("prod".equalsIgnoreCase(appEnv) || "staging".equalsIgnoreCase(appEnv))
                && environment.getProperty("app.db-url-provided", "").isBlank();
    }

    @GetMapping
    public ApiResponse<Page<Map<String, Object>>> listIncidents(
            @RequestParam(required = false) String cityId,
            @RequestParam(required = false) String wardId,
            @RequestParam(required = false) IssueCategory category,
            @RequestParam(required = false) IncidentStatus status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @RequestParam(required = false) Boolean hasAiAnalysis,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal caller) {
        int clamped = Math.min(Math.max(size, 1), 100);
        if (isDatabaseUnconfiguredInDev()) {
            return ApiResponse.ok(Page.empty(PageRequest.of(Math.max(0, page), clamped)));
        }
        String scopedCity = resolvePublicOrScopedCity(caller, cityId);
        boolean exactAllowed = canSeeExactCityDetails(caller, scopedCity);
        try {
            return ApiResponse.ok(incidentService.listIncidents(
                    scopedCity, wardId, category, status, priority, q, fromDate, toDate, hasAiAnalysis, !exactAllowed,
                    PageRequest.of(Math.max(0, page), clamped)));
        } catch (DataAccessException ex) {
            if (isDatabaseUnconfiguredInDev()) {
                return ApiResponse.ok(Page.empty(PageRequest.of(Math.max(0, page), clamped)));
            }
            throw ex;
        }
    }

    @GetMapping("/map")
    public ApiResponse<List<Map<String, Object>>> mapIncidents(
            @RequestParam(required = false) String cityId,
            @RequestParam(required = false) IssueCategory category,
            @RequestParam(required = false) IncidentStatus status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @AuthenticationPrincipal UserPrincipal caller) {
        if (isDatabaseUnconfiguredInDev()) {
            return ApiResponse.ok(List.of());
        }
        String scopedCity = resolvePublicOrScopedCity(caller, cityId);
        boolean exactAllowed = canSeeExactCityDetails(caller, scopedCity);
        try {
            return ApiResponse.ok(incidentService.listIncidents(
                    scopedCity, category, status, priority, q, fromDate, toDate, null, !exactAllowed,
                    PageRequest.of(0, 200)).getContent());
        } catch (DataAccessException ex) {
            if (isDatabaseUnconfiguredInDev()) {
                return ApiResponse.ok(List.of());
            }
            throw ex;
        }
    }

    @GetMapping("/nearby")
    public ApiResponse<List<Map<String, Object>>> nearbyIncidents(
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(defaultValue = "3000") double radiusMeters,
            @RequestParam(required = false) IssueCategory category,
            @RequestParam(required = false) IncidentStatus status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        if (isDatabaseUnconfiguredInDev()) {
            return ApiResponse.ok(List.of());
        }
        String effectiveCity = (cityId != null && !cityId.isBlank())
                ? cityId.trim() : appProperties.getCity().getDefaultId();
        boolean exactAllowed = canSeeExactCityDetails(caller, effectiveCity);
        try {
            return ApiResponse.ok(incidentService.findNearby(
                    effectiveCity, lat, lng, radiusMeters, category, status, priority, q, fromDate, toDate, !exactAllowed));
        } catch (DataAccessException ex) {
            if (isDatabaseUnconfiguredInDev()) {
                return ApiResponse.ok(List.of());
            }
            throw ex;
        }
    }

    private String resolvePublicOrScopedCity(UserPrincipal caller, String requestedCityId) {
        if (requestedCityId != null && !requestedCityId.isBlank()) {
            return requestedCityId.trim();
        }
        if (caller != null && caller.getRole().isAuthority() && caller.getRole() != Role.PLATFORM_ADMIN) {
            return caller.getCityId();
        }
        return null;
    }

    private boolean canSeeExactCityDetails(UserPrincipal caller, String targetCityId) {
        if (caller == null || !caller.getRole().isAuthority()) {
            return false;
        }
        if (caller.getRole() == Role.PLATFORM_ADMIN) {
            return true;
        }
        return targetCityId != null && targetCityId.equals(caller.getCityId());
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> getIncident(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(incidentService.getIncidentDetails(id, caller));
    }

    @GetMapping("/{id}/duplicate-suggestions")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<List<DuplicateSuggestion>> duplicateSuggestions(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(evidenceFusionService.getSuggestionsForIncident(id, caller));
    }

    @PostMapping("/{id}/duplicate-suggestions/{suggestionId}/review")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<DuplicateSuggestion> reviewDuplicateSuggestion(
            @PathVariable String id,
            @PathVariable String suggestionId,
            @Valid @RequestBody ReviewDtos.DuplicateReviewRequest request,
            @AuthenticationPrincipal UserPrincipal reviewer) {
        DuplicateSuggestion updated = evidenceFusionService.reviewSuggestion(
                id, suggestionId, request.decision(), request.note(), reviewer);
        return ApiResponse.ok("Duplicate suggestion reviewed", updated);
    }

    @PostMapping("/{id}/merges/{mergeId}/reverse")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Incident> reverseMerge(
            @PathVariable String id,
            @PathVariable String mergeId,
            @RequestBody(required = false) ReviewDtos.ReverseMergeRequest request,
            @AuthenticationPrincipal UserPrincipal reviewer) {
        String reason = request != null ? request.reason() : "Reversed by reviewer";
        Incident updated = evidenceFusionService.reverseMerge(id, mergeId, reason, reviewer);
        return ApiResponse.ok("Merge reversed", updated);
    }

    @PostMapping("/{id}/verify")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Incident> verifyIncident(
            @PathVariable String id,
            @RequestBody(required = false) ReviewDtos.VerifyIncidentRequest request,
            @AuthenticationPrincipal UserPrincipal reviewer) {
        ReviewDtos.VerifyIncidentRequest payload = request != null
                ? request : new ReviewDtos.VerifyIncidentRequest(true, "Confirmed by reviewer");
        return ApiResponse.ok("Incident verification recorded",
                authorityReviewService.verifyIncident(id, payload, reviewer));
    }

    @PatchMapping("/{id}/review")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Incident> overrideReview(
            @PathVariable String id,
            @RequestBody ReviewDtos.ReviewerOverrideRequest request,
            @AuthenticationPrincipal UserPrincipal reviewer) {
        return ApiResponse.ok("Reviewer assessment saved",
                authorityReviewService.overrideReview(id, request, reviewer));
    }
}
