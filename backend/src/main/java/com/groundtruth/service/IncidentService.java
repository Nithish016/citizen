package com.groundtruth.service;

import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.DuplicateSuggestion;
import com.groundtruth.model.GeoJsonPoint;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentReview;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Report;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.AuditLogRepository;
import com.groundtruth.repository.DuplicateSuggestionRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentReviewRepository;
import com.groundtruth.repository.IncidentUpdateRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class IncidentService {

    private final IncidentRepository incidentRepository;
    private final ReportRepository reportRepository;
    private final EvidenceRepository evidenceRepository;
    private final IncidentUpdateRepository updateRepository;
    private final AIAnalysisRepository aiAnalysisRepository;
    private final DuplicateSuggestionRepository suggestionRepository;
    private final IncidentReviewRepository reviewRepository;
    private final AuditLogRepository auditLogRepository;
    private final CityAccessValidator cityAccessValidator;

    public IncidentService(IncidentRepository incidentRepository,
                           ReportRepository reportRepository,
                           EvidenceRepository evidenceRepository,
                           IncidentUpdateRepository updateRepository,
                           AIAnalysisRepository aiAnalysisRepository,
                           DuplicateSuggestionRepository suggestionRepository,
                           IncidentReviewRepository reviewRepository,
                           AuditLogRepository auditLogRepository,
                           CityAccessValidator cityAccessValidator) {
        this.incidentRepository = incidentRepository;
        this.reportRepository = reportRepository;
        this.evidenceRepository = evidenceRepository;
        this.updateRepository = updateRepository;
        this.aiAnalysisRepository = aiAnalysisRepository;
        this.suggestionRepository = suggestionRepository;
        this.reviewRepository = reviewRepository;
        this.auditLogRepository = auditLogRepository;
        this.cityAccessValidator = cityAccessValidator;
    }

    public Page<Map<String, Object>> listIncidents(String cityId,
                                                   IssueCategory category,
                                                   IncidentStatus status,
                                                   String priority,
                                                   String query,
                                                   Instant fromDate,
                                                   Instant toDate,
                                                   Boolean hasAiAnalysis,
                                                   boolean approximateLocation,
                                                   Pageable pageable) {
        return listIncidents(cityId, null, category, status, priority, query,
                fromDate, toDate, hasAiAnalysis, approximateLocation, pageable);
    }

    public Page<Map<String, Object>> listIncidents(String cityId,
                                                   String wardId,
                                                   IssueCategory category,
                                                   IncidentStatus status,
                                                   String priority,
                                                   String query,
                                                   Instant fromDate,
                                                   Instant toDate,
                                                   Boolean hasAiAnalysis,
                                                   boolean approximateLocation,
                                                   Pageable pageable) {
        List<Incident> source = (cityId != null && !cityId.isBlank())
                ? incidentRepository.findByCityIdOrderByCreatedAtDesc(cityId)
                : incidentRepository.findAll();

        String matchedIncidentIdFromReportRef = null;
        if (query != null && query.trim().toUpperCase().contains("-RPT-")) {
            matchedIncidentIdFromReportRef = reportRepository.findByReferenceCode(query.trim().toUpperCase())
                    .map(Report::getIncidentId)
                    .orElse(null);
        }
        final String refMatchedIncidentId = matchedIncidentIdFromReportRef;

        Set<String> incidentsWithAi = null;
        if (Boolean.TRUE.equals(hasAiAnalysis)) {
            List<AIAnalysis> analyses = (cityId != null && !cityId.isBlank())
                    ? aiAnalysisRepository.findByCityIdOrderByCreatedAtDesc(cityId)
                    : aiAnalysisRepository.findAll();
            incidentsWithAi = analyses.stream()
                    .map(AIAnalysis::getIncidentId)
                    .filter(id -> id != null && !id.isBlank())
                    .collect(Collectors.toSet());
        }
        final Set<String> aiIncidentFilter = incidentsWithAi;

        List<Map<String, Object>> items = source.stream()
                .filter(i -> i.getMergedIntoIncidentId() == null)
                .filter(i -> cityId == null || cityId.isBlank() || cityId.equals(i.getCityId()))
                .filter(i -> wardId == null || wardId.isBlank() || wardId.trim().equalsIgnoreCase(i.getWardId()))
                .filter(i -> category == null || category == i.getCategory())
                .filter(i -> status == null || status == i.getStatus())
                .filter(i -> priority == null || priority.isBlank() || priority.equalsIgnoreCase(i.getPriority()))
                .filter(i -> (refMatchedIncidentId != null && refMatchedIncidentId.equals(i.getId())) || matchesSearch(i, query))
                .filter(i -> fromDate == null || (i.getCreatedAt() != null && !i.getCreatedAt().isBefore(fromDate)))
                .filter(i -> toDate == null || (i.getCreatedAt() != null && !i.getCreatedAt().isAfter(toDate)))
                .filter(i -> aiIncidentFilter == null || aiIncidentFilter.contains(i.getId()))
                .sorted((a, b) -> Double.compare(b.getPriorityScore(), a.getPriorityScore()))
                .map(i -> toPublicSummary(i, approximateLocation))
                .toList();

        int start = (int) Math.min(pageable.getOffset(), items.size());
        int end = Math.min(start + pageable.getPageSize(), items.size());
        return new PageImpl<>(items.subList(start, end), pageable, items.size());
    }

    public List<Map<String, Object>> findNearby(String cityId,
                                                double lat,
                                                double lng,
                                                double radiusMeters,
                                                IssueCategory category,
                                                IncidentStatus status,
                                                String priority,
                                                String query,
                                                Instant fromDate,
                                                Instant toDate,
                                                boolean approximateLocation) {
        double effectiveRadius = Math.max(100.0, radiusMeters);
        return incidentRepository.findNearby(cityId, lat, lng, effectiveRadius).stream()
                .filter(i -> i.getMergedIntoIncidentId() == null)
                .filter(i -> category == null || category == i.getCategory())
                .filter(i -> status == null || status == i.getStatus())
                .filter(i -> priority == null || priority.isBlank() || priority.equalsIgnoreCase(i.getPriority()))
                .filter(i -> matchesSearch(i, query))
                .filter(i -> fromDate == null || (i.getCreatedAt() != null && !i.getCreatedAt().isBefore(fromDate)))
                .filter(i -> toDate == null || (i.getCreatedAt() != null && !i.getCreatedAt().isAfter(toDate)))
                .map(i -> toPublicSummary(i, approximateLocation))
                .toList();
    }

    public Map<String, Object> getIncidentDetails(String id, UserPrincipal caller) {
        Incident incident = incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + id));

        boolean isAuthorizedAuthority = false;
        if (caller != null && caller.getRole().isAuthority()) {
            cityAccessValidator.assertCanAccessCity(caller, incident.getCityId());
            isAuthorizedAuthority = true;
        }

        List<Map<String, Object>> publicEvidence = evidenceRepository.findByIncidentIdOrderByUploadedAtDesc(id)
                .stream()
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", e.getId());
                    m.put("url", e.getUrl());
                    m.put("evidenceType", e.getEvidenceType());
                    m.put("caption", e.getCaption());
                    m.put("verified", e.isVerified());
                    m.put("uploadedAt", e.getUploadedAt());
                    return m;
                }).toList();

        List<Map<String, Object>> publicUpdates = updateRepository.findByIncidentIdOrderByCreatedAtAsc(id)
                .stream()
                .map(u -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", u.getId());
                    m.put("status", u.getStatus());
                    m.put("note", u.getNote());
                    m.put("createdAt", u.getCreatedAt());
                    return m;
                }).toList();

        List<AIAnalysis> analyses = aiAnalysisRepository.findByIncidentIdOrderByCreatedAtDesc(id);

        Map<String, Object> dto = new LinkedHashMap<>(toPublicSummary(incident, !isAuthorizedAuthority));
        dto.put("priorityBreakdown", incident.getPriorityBreakdown());
        dto.put("evidence", publicEvidence);
        dto.put("updates", publicUpdates);
        dto.put("aiAnalysis", analyses.isEmpty() ? null : analyses.get(0));

        if (caller != null && incident.getReportIds() != null && !incident.getReportIds().isEmpty()) {
            boolean canSeeAllReports = isAuthorizedAuthority;
            List<Report> callerReports = reportRepository.findAllById(incident.getReportIds()).stream()
                    .filter(r -> canSeeAllReports || caller.getId().equals(r.getReporterId()))
                    .toList();
            if (!callerReports.isEmpty()) {
                dto.put("myReportIds", callerReports.stream().map(Report::getId).toList());
            }
        }

        if (isAuthorizedAuthority) {
            List<DuplicateSuggestion> suggestions = suggestionRepository.findByTargetIncidentIdOrderBySimilarityScoreDesc(id);
            List<IncidentReview> reviews = reviewRepository.findByIncidentIdOrderByCreatedAtDesc(id);
            List<Report> reports = incident.getReportIds() != null && !incident.getReportIds().isEmpty()
                    ? reportRepository.findAllById(incident.getReportIds())
                    : List.of();

            dto.put("reportIds", incident.getReportIds());
            dto.put("assignedReviewerId", incident.getAssignedReviewerId());
            dto.put("assignedReviewerEmail", incident.getAssignedReviewerEmail());
            dto.put("verifiedBy", incident.getVerifiedBy());
            dto.put("verifiedAt", incident.getVerifiedAt());
            dto.put("verificationNote", incident.getVerificationNote());
            dto.put("internalNotes", incident.getInternalNotes());
            dto.put("fusionHistory", incident.getFusionHistory());
            dto.put("duplicateSuggestions", suggestions);
            dto.put("reviews", reviews);
            dto.put("auditLogs", auditLogRepository.findByTargetIdOrderByCreatedAtDesc(id));
            dto.put("reports", reports.stream().map(r -> Map.of(
                    "id", r.getId(),
                    "referenceCode", r.getReferenceCode(),
                    "description", r.getDescription(),
                    "createdAt", r.getCreatedAt()
            )).toList());
        }

        return dto;
    }

    public Map<String, Object> toPublicSummary(Incident incident, boolean approximateLocation) {
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", incident.getId());
        dto.put("incidentCode", incident.getIncidentCode());
        dto.put("cityId", incident.getCityId());
        dto.put("wardId", incident.getWardId());
        dto.put("departmentId", incident.getDepartmentId());
        dto.put("category", incident.getCategory());
        dto.put("aiCategory", incident.getAiCategory());
        dto.put("title", incident.getTitle());
        dto.put("summary", incident.getSummary());
        dto.put("status", incident.getStatus());
        dto.put("priority", incident.getPriority());
        dto.put("priorityScore", incident.getPriorityScore());
        dto.put("location", approximateLocation ? roundPoint(incident.getLocation()) : incident.getLocation());
        dto.put("approximateLocation", approximateLocation);
        dto.put("reportCount", incident.getReportCount());
        dto.put("verified", incident.isVerified());
        dto.put("createdAt", incident.getCreatedAt());
        dto.put("updatedAt", incident.getUpdatedAt());
        return dto;
    }

    private GeoJsonPoint roundPoint(GeoJsonPoint pt) {
        if (pt == null) return null;
        double lng = Math.round(pt.getX() * 1000.0) / 1000.0;
        double lat = Math.round(pt.getY() * 1000.0) / 1000.0;
        return new GeoJsonPoint(lng, lat);
    }

    private boolean matchesSearch(Incident i, String query) {
        if (query == null || query.isBlank()) return true;
        String q = query.trim().toLowerCase();
        return (i.getIncidentCode() != null && i.getIncidentCode().toLowerCase().contains(q))
                || (i.getTitle() != null && i.getTitle().toLowerCase().contains(q))
                || (i.getSummary() != null && i.getSummary().toLowerCase().contains(q));
    }
}
