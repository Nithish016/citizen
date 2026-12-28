package com.groundtruth.controller;

import com.groundtruth.config.CityBootstrapRunner;
import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.integration.MunicipalGrievanceGateway;
import com.groundtruth.model.City;
import com.groundtruth.model.CommunityFeedback;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.PrivacyRequest;
import com.groundtruth.repository.CityRepository;
import com.groundtruth.repository.CommunityFeedbackRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.PrivacyRequestRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.AuditLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1")
public class TransparencyController {

    private final CityRepository cityRepository;
    private final IncidentRepository incidentRepository;
    private final CommunityFeedbackRepository feedbackRepository;
    private final PrivacyRequestRepository privacyRequestRepository;
    private final AuditLogService auditLogService;
    private final MunicipalGrievanceGateway municipalGrievanceGateway;
    private final ReportRepository reportRepository;

    @Autowired(required = false)
    private Environment environment;

    public TransparencyController(CityRepository cityRepository,
                                  IncidentRepository incidentRepository,
                                  CommunityFeedbackRepository feedbackRepository,
                                  PrivacyRequestRepository privacyRequestRepository,
                                  AuditLogService auditLogService,
                                  MunicipalGrievanceGateway municipalGrievanceGateway) {
        this(cityRepository, incidentRepository, feedbackRepository, privacyRequestRepository,
                auditLogService, municipalGrievanceGateway, null);
    }

    @Autowired
    public TransparencyController(CityRepository cityRepository,
                                  IncidentRepository incidentRepository,
                                  CommunityFeedbackRepository feedbackRepository,
                                  PrivacyRequestRepository privacyRequestRepository,
                                  AuditLogService auditLogService,
                                  MunicipalGrievanceGateway municipalGrievanceGateway,
                                  ReportRepository reportRepository) {
        this.cityRepository = cityRepository;
        this.incidentRepository = incidentRepository;
        this.feedbackRepository = feedbackRepository;
        this.privacyRequestRepository = privacyRequestRepository;
        this.auditLogService = auditLogService;
        this.municipalGrievanceGateway = municipalGrievanceGateway;
        this.reportRepository = reportRepository;
    }

    @GetMapping("/public/cities/{cityId}/stats")
    @Cacheable(value = "publicCityStats", key = "#cityId")
    public ResponseEntity<Map<String, Object>> getPublicCityStats(@PathVariable String cityId) {
        String appEnv = environment != null ? environment.getProperty("app.env", "dev") : "dev";
        boolean dbUnconfigured = environment != null
                && ("prod".equalsIgnoreCase(appEnv) || "staging".equalsIgnoreCase(appEnv))
                && environment.getProperty("app.db-url-provided", "").isBlank();
        City city;
        List<Incident> incidents;
        long totalSubmittedReports;
        if (dbUnconfigured) {
            city = CityBootstrapRunner.buildDefaultIndianCities().stream()
                    .filter(c -> c.getCityId().equalsIgnoreCase(cityId))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("City not found: " + cityId));
            incidents = List.of();
            totalSubmittedReports = 0L;
        } else {
            try {
                city = cityRepository.findByCityId(cityId)
                        .orElseThrow(() -> new ResourceNotFoundException("City not found: " + cityId));
                incidents = incidentRepository.findByCityIdOrderByCreatedAtDesc(cityId);
                totalSubmittedReports = reportRepository != null ? reportRepository.countByCityId(cityId) : 0L;
            } catch (DataAccessException ex) {
                throw ex;
            }
        }

        long totalIncidents = incidents.size();
        long verifiedIncidents = incidents.stream().filter(Incident::isVerified).count();
        long confirmedIncidents = incidents.stream()
                .filter(i -> i.getStatus() == IncidentStatus.CONFIRMED || i.isVerified()).count();
        long underReviewIncidents = incidents.stream()
                .filter(i -> i.getStatus() == IncidentStatus.UNDER_REVIEW).count();
        long resolvedIncidents = incidents.stream()
                .filter(i -> i.getStatus() == IncidentStatus.RESOLVED).count();
        long activeIncidents = incidents.stream()
                .filter(i -> i.getStatus() != IncidentStatus.RESOLVED && i.getStatus() != IncidentStatus.REJECTED)
                .count();

        Map<String, Long> byStatus = incidents.stream()
                .collect(Collectors.groupingBy(
                        i -> i.getStatus() != null ? i.getStatus().name() : IncidentStatus.SUBMITTED.name(),
                        Collectors.counting()));
        Map<String, Long> byCategory = incidents.stream()
                .collect(Collectors.groupingBy(
                        i -> i.getCategory() != null ? i.getCategory().name() : "OTHER_INFRASTRUCTURE",
                        Collectors.counting()));
        Map<String, Long> publicWardDistribution = incidents.stream()
                .filter(i -> i.getWardId() != null && !i.getWardId().isBlank())
                .collect(Collectors.groupingBy(Incident::getWardId, Collectors.counting()));

        String lastUpdatedAt = incidents.stream()
                .map(i -> i.getUpdatedAt() != null ? i.getUpdatedAt() : i.getCreatedAt())
                .filter(Objects::nonNull)
                .max(Instant::compareTo)
                .map(Instant::toString)
                .orElse("NOT ENOUGH DATA");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("cityId", city.getCityId());
        body.put("cityName", city.getName());
        body.put("state", city.getState());
        body.put("supportedLanguages", city.getSupportedLanguages());
        body.put("retentionDays", city.getRetentionDays());
        body.put("totalSubmittedReports", totalSubmittedReports);
        body.put("totalIncidents", totalIncidents);
        body.put("verifiedIncidents", verifiedIncidents);
        body.put("confirmedIncidents", confirmedIncidents);
        body.put("underReviewIncidents", underReviewIncidents);
        body.put("resolvedIncidents", resolvedIncidents);
        body.put("activeIncidents", activeIncidents);
        body.put("byStatus", byStatus);
        body.put("byCategory", byCategory);
        body.put("publicWardDistribution", publicWardDistribution);
        body.put("lastUpdatedAt", lastUpdatedAt);
        body.put("officialMunicipalIntegrationActive", municipalGrievanceGateway.isAuthorized());
        body.put("disclaimer", "GroundTruth AI is an independent citizen civic intelligence platform. Human verification on GroundTruth AI does NOT equal official municipal registration or government resolution unless an authorized city integration is active.");
        body.put("statusDefinitions", Map.of(
                "SUBMITTED", "Initial report received and awaiting reviewer triage.",
                "UNDER_REVIEW", "Reviewer inspecting uploaded evidence and duplicate suggestions.",
                "CONFIRMED", "Manually verified by an authorized GroundTruth AI reviewer (not an official municipal action).",
                "ASSIGNED", "Routed to a configured city workflow department.",
                "IN_PROGRESS", "Field work or remediation tracked in GroundTruth AI.",
                "RESOLVED", "Marked resolved after review; resolution evidence attached when available.",
                "REJECTED", "Closed as invalid, off-topic, or unsubstantiated."
        ));
        return ResponseEntity.ok(body);
    }

    @GetMapping("/public/integrations/status")
    public ResponseEntity<Map<String, Object>> getIntegrationStatus() {
        return ResponseEntity.ok(Map.of(
                "systemName", municipalGrievanceGateway.systemName(),
                "authorized", municipalGrievanceGateway.isAuthorized(),
                "disclaimer", "No official municipal API integration is claimed or active unless explicitly authorized and configured."
        ));
    }

    @GetMapping("/public/incidents/{id}/feedback")
    public ResponseEntity<Map<String, Object>> listIncidentFeedback(@PathVariable String id) {
        Incident incident = incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + id));
        List<CommunityFeedback> items = feedbackRepository.findByIncidentIdOrderByCreatedAtDesc(incident.getId());
        double avgRating = items.stream()
                .map(CommunityFeedback::getRating)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .average()
                .orElse(0.0);
        // Strip userId in public response to protect citizen privacy
        List<Map<String, Object>> safeItems = items.stream().map(f -> Map.<String, Object>of(
                "id", f.getId(),
                "feedbackType", f.getFeedbackType() != null ? f.getFeedbackType() : "EXPERIENCE_RATING",
                "rating", f.getRatingOrZero(),
                "resolvedToSatisfaction", f.isResolvedToSatisfaction(),
                "comment", f.getComment() != null ? f.getComment() : "",
                "createdAt", f.getCreatedAt() != null ? f.getCreatedAt().toString() : ""
        )).toList();
        return ResponseEntity.ok(Map.of(
                "incidentId", incident.getId(),
                "count", items.size(),
                "averageRating", Math.round(avgRating * 100.0) / 100.0,
                "items", safeItems
        ));
    }

    @PostMapping("/public/incidents/{id}/feedback")
    @CacheEvict(value = "publicCityStats", allEntries = true)
    public ResponseEntity<Map<String, Object>> submitIncidentFeedback(
            @PathVariable String id,
            @RequestBody Map<String, Object> payload,
            @AuthenticationPrincipal UserPrincipal principal) {
        Incident incident = incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + id));

        int rating = payload.get("rating") instanceof Number num ? num.intValue() : 0;
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5.");
        }
        boolean satisfied = Boolean.TRUE.equals(payload.get("resolvedToSatisfaction"));
        String comment = payload.get("comment") != null ? payload.get("comment").toString().trim() : "";
        if (comment.length() > 500) {
            comment = comment.substring(0, 500);
        }

        CommunityFeedback feedback = new CommunityFeedback();
        feedback.setCityId(incident.getCityId());
        feedback.setIncidentId(incident.getId());
        feedback.setUserId(principal != null ? principal.getId() : null);
        feedback.setFeedbackType("EXPERIENCE_RATING");
        feedback.setRating(rating);
        feedback.setResolvedToSatisfaction(satisfied);
        feedback.setComment(comment);
        CommunityFeedback saved = feedbackRepository.save(feedback);

        return ResponseEntity.ok(Map.of(
                "id", saved.getId(),
                "incidentId", saved.getIncidentId(),
                "rating", saved.getRatingOrZero(),
                "resolvedToSatisfaction", saved.isResolvedToSatisfaction(),
                "comment", saved.getComment()
        ));
    }

    @PostMapping("/privacy/requests")
    public ResponseEntity<PrivacyRequest> submitPrivacyRequest(
            @RequestBody Map<String, String> payload,
            @AuthenticationPrincipal UserPrincipal principal) {
        String type = payload.getOrDefault("requestType", "").trim().toUpperCase();
        if (!"CORRECTION".equals(type) && !"DELETION".equals(type)) {
            throw new IllegalArgumentException("requestType must be CORRECTION or DELETION.");
        }
        String details = payload.getOrDefault("details", "").trim();
        if (details.isBlank()) {
            throw new IllegalArgumentException("Details explaining the privacy request are required.");
        }

        PrivacyRequest req = new PrivacyRequest();
        req.setUserId(principal.getId());
        req.setCityId(principal.getCityId());
        req.setRequestType(type);
        req.setTargetRecordId(payload.getOrDefault("targetRecordId", "").trim());
        req.setDetails(details.length() > 1000 ? details.substring(0, 1000) : details);
        req.setStatus("OPEN");
        PrivacyRequest saved = privacyRequestRepository.save(req);

        auditLogService.record(principal.getCityId(), principal, "PRIVACY_REQUEST_CREATED",
                "PrivacyRequest", saved.getId(), Map.of("requestType", type));
        return ResponseEntity.ok(saved);
    }

    @GetMapping("/privacy/requests/my")
    public ResponseEntity<List<PrivacyRequest>> listMyPrivacyRequests(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(privacyRequestRepository.findByUserIdOrderByCreatedAtDesc(principal.getId()));
    }
}
