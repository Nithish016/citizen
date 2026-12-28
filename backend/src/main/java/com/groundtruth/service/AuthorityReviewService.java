package com.groundtruth.service;

import com.groundtruth.dto.ReviewDtos;
import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.AIAnalysisStatus;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.AuditLog;
import com.groundtruth.model.DuplicateDecisionStatus;
import com.groundtruth.model.DuplicateSuggestion;
import com.groundtruth.model.Evidence;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentReview;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IncidentUpdate;
import com.groundtruth.model.SeverityLevel;
import com.groundtruth.model.User;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.AuditLogRepository;
import com.groundtruth.repository.DuplicateSuggestionRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentReviewRepository;
import com.groundtruth.repository.IncidentUpdateRepository;
import com.groundtruth.repository.UserRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AuthorityReviewService {

    private final IncidentRepository incidentRepository;
    private final IncidentReviewRepository reviewRepository;
    private final IncidentUpdateRepository updateRepository;
    private final AIAnalysisRepository aiAnalysisRepository;
    private final DuplicateSuggestionRepository suggestionRepository;
    private final EvidenceRepository evidenceRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;
    private final AuditLogRepository auditLogRepository;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;
    private final CityAccessValidator cityAccessValidator;
    private final AIUsagePolicyService aiUsagePolicyService;

    public AuthorityReviewService(IncidentRepository incidentRepository,
                                  IncidentReviewRepository reviewRepository,
                                  IncidentUpdateRepository updateRepository,
                                  AIAnalysisRepository aiAnalysisRepository,
                                  DuplicateSuggestionRepository suggestionRepository,
                                  EvidenceRepository evidenceRepository,
                                  UserRepository userRepository,
                                  StorageService storageService,
                                  AuditLogRepository auditLogRepository,
                                  AuditLogService auditLogService,
                                  NotificationService notificationService,
                                  CityAccessValidator cityAccessValidator) {
        this(incidentRepository, reviewRepository, updateRepository, aiAnalysisRepository,
                suggestionRepository, evidenceRepository, userRepository, storageService,
                auditLogRepository, auditLogService, notificationService, cityAccessValidator, null);
    }

    @Autowired
    public AuthorityReviewService(IncidentRepository incidentRepository,
                                  IncidentReviewRepository reviewRepository,
                                  IncidentUpdateRepository updateRepository,
                                  AIAnalysisRepository aiAnalysisRepository,
                                  DuplicateSuggestionRepository suggestionRepository,
                                  EvidenceRepository evidenceRepository,
                                  UserRepository userRepository,
                                  StorageService storageService,
                                  AuditLogRepository auditLogRepository,
                                  AuditLogService auditLogService,
                                  NotificationService notificationService,
                                  CityAccessValidator cityAccessValidator,
                                  AIUsagePolicyService aiUsagePolicyService) {
        this.incidentRepository = incidentRepository;
        this.reviewRepository = reviewRepository;
        this.updateRepository = updateRepository;
        this.aiAnalysisRepository = aiAnalysisRepository;
        this.suggestionRepository = suggestionRepository;
        this.evidenceRepository = evidenceRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
        this.auditLogRepository = auditLogRepository;
        this.auditLogService = auditLogService;
        this.notificationService = notificationService;
        this.cityAccessValidator = cityAccessValidator;
        this.aiUsagePolicyService = aiUsagePolicyService;
    }

    public Incident verifyIncident(String incidentId, ReviewDtos.VerifyIncidentRequest request, UserPrincipal reviewer) {
        Incident incident = findIncident(incidentId);
        cityAccessValidator.assertCanAccessCity(reviewer, incident.getCityId());
        boolean verified = request.verified() == null || request.verified();

        incident.setVerified(verified);
        incident.setVerifiedBy(reviewer.getEmail());
        incident.setVerifiedAt(Instant.now());
        incident.setVerificationNote(request.note());
        if (verified && (incident.getStatus() == IncidentStatus.SUBMITTED
                || incident.getStatus() == IncidentStatus.OPEN
                || incident.getStatus() == IncidentStatus.UNDER_REVIEW)) {
            incident.setStatus(IncidentStatus.CONFIRMED);
        }

        Incident saved = incidentRepository.save(incident);

        IncidentReview review = new IncidentReview();
        review.setIncidentId(incident.getId());
        review.setCityId(incident.getCityId());
        review.setReviewerId(reviewer.getId());
        review.setReviewerEmail(reviewer.getEmail());
        review.setReviewerRole(reviewer.getRole());
        review.setActionType("VERIFY");
        review.setVerifiedDecision(verified);
        review.setNotes(request.note());
        reviewRepository.save(review);

        IncidentUpdate update = new IncidentUpdate();
        update.setCityId(incident.getCityId());
        update.setIncidentId(incident.getId());
        update.setStatus(saved.getStatus().name());
        update.setNote(verified
                ? "Confirmed by reviewer" + (request.note() != null ? ": " + request.note() : "")
                : "Verification withheld" + (request.note() != null ? ": " + request.note() : ""));
        update.setActorId(reviewer.getId());
        update.setActorName(reviewer.getEmail());
        updateRepository.save(update);

        auditLogService.record(incident.getCityId(), reviewer, "INCIDENT_VERIFIED",
                "Incident", incident.getId(),
                Map.of("verified", verified, "note", request.note() != null ? request.note() : ""));

        notifyContributors(incident,
                "Incident Confirmed: " + incident.getIncidentCode(),
                verified ? "An authorized reviewer has confirmed this incident."
                        : "Verification was withheld by reviewer.");

        return saved;
    }

    public Incident overrideReview(String incidentId, ReviewDtos.ReviewerOverrideRequest request, UserPrincipal reviewer) {
        Incident incident = findIncident(incidentId);
        cityAccessValidator.assertCanAccessCity(reviewer, incident.getCityId());

        AICategory prevCat = incident.getAiCategory() != null
                ? incident.getAiCategory()
                : AICategory.fromIssueCategory(incident.getCategory());
        SeverityLevel prevSev = parseSeverity(incident.getPriority());
        double prevScore = incident.getPriorityScore();

        if (request.correctedCategory() != null) {
            incident.setAiCategory(request.correctedCategory());
            incident.setCategory(request.correctedCategory().toIssueCategory());
        }
        if (request.adjustedSeverity() != null) {
            incident.setPriority(request.adjustedSeverity().name());
        }
        if (request.adjustedPriorityScore() != null) {
            double clamped = Math.max(0.0, Math.min(100.0, request.adjustedPriorityScore()));
            incident.setPriorityScore(clamped);
            Map<String, Object> breakdown = new LinkedHashMap<>(incident.getPriorityBreakdown());
            breakdown.put("reviewerOverrideScore", clamped);
            breakdown.put("reviewerOverrideBy", reviewer.getEmail());
            incident.setPriorityBreakdown(breakdown);
        }
        if (request.departmentId() != null && !request.departmentId().isBlank()) {
            incident.setDepartmentId(request.departmentId().trim());
            if (incident.getStatus() == IncidentStatus.SUBMITTED
                    || incident.getStatus() == IncidentStatus.UNDER_REVIEW
                    || incident.getStatus() == IncidentStatus.CONFIRMED
                    || incident.getStatus() == IncidentStatus.OPEN) {
                incident.setStatus(IncidentStatus.ASSIGNED);
            }
        }
        if (request.status() != null) {
            incident.setStatus(request.status());
        }
        if (request.internalNote() != null && !request.internalNote().isBlank()) {
            incident.getInternalNotes().add(
                    "[" + reviewer.getEmail() + "] " + request.internalNote().trim());
        }

        Incident saved = incidentRepository.save(incident);

        IncidentReview review = new IncidentReview();
        review.setIncidentId(incident.getId());
        review.setCityId(incident.getCityId());
        review.setReviewerId(reviewer.getId());
        review.setReviewerEmail(reviewer.getEmail());
        review.setReviewerRole(reviewer.getRole());
        review.setActionType("REVIEWER_OVERRIDE");
        review.setPreviousCategory(prevCat);
        review.setUpdatedCategory(saved.getAiCategory());
        review.setPreviousSeverity(prevSev);
        review.setUpdatedSeverity(parseSeverity(saved.getPriority()));
        review.setPreviousPriorityScore(prevScore);
        review.setUpdatedPriorityScore(saved.getPriorityScore());
        review.setNotes(request.notes());
        reviewRepository.save(review);

        IncidentUpdate update = new IncidentUpdate();
        update.setCityId(incident.getCityId());
        update.setIncidentId(incident.getId());
        update.setStatus(saved.getStatus().name());
        update.setNote(request.notes() != null && !request.notes().isBlank()
                ? request.notes()
                : "Reviewer updated incident assessment (" + saved.getStatus().name() + ").");
        update.setActorId(reviewer.getId());
        update.setActorName(reviewer.getEmail());
        updateRepository.save(update);

        auditLogService.record(incident.getCityId(), reviewer, "REVIEWER_AI_OVERRIDE",
                "Incident", incident.getId(),
                Map.of(
                        "status", saved.getStatus().name(),
                        "updatedPriority", saved.getPriority(),
                        "updatedPriorityScore", saved.getPriorityScore()
                ));

        notifyContributors(incident,
                "Status Updated: " + incident.getIncidentCode(),
                "Incident status is now " + saved.getStatus().name() + ".");

        return saved;
    }

    public Incident assignReviewer(String incidentId, String reviewerIdentifier, UserPrincipal actor) {
        Incident incident = findIncident(incidentId);
        cityAccessValidator.assertCanAccessCity(actor, incident.getCityId());

        User target = userRepository.findByEmail(reviewerIdentifier.trim().toLowerCase())
                .or(() -> userRepository.findById(reviewerIdentifier.trim()))
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer not found: " + reviewerIdentifier));

        if (!target.getRole().isAuthority()) {
            throw new IllegalArgumentException("Assigned user must have REVIEWER or ADMIN authority role.");
        }
        if (target.getCityId() != null && !target.getCityId().equals(incident.getCityId())) {
            throw new IllegalArgumentException("Cannot assign a reviewer from a different city.");
        }

        incident.setAssignedReviewerId(target.getId());
        incident.setAssignedReviewerEmail(target.getEmail());
        if (incident.getStatus() == IncidentStatus.SUBMITTED
                || incident.getStatus() == IncidentStatus.UNDER_REVIEW
                || incident.getStatus() == IncidentStatus.CONFIRMED
                || incident.getStatus() == IncidentStatus.OPEN) {
            incident.setStatus(IncidentStatus.ASSIGNED);
        }
        Incident saved = incidentRepository.save(incident);

        IncidentUpdate update = new IncidentUpdate();
        update.setCityId(incident.getCityId());
        update.setIncidentId(incident.getId());
        update.setStatus(saved.getStatus().name());
        update.setNote("Assigned to reviewer " + target.getFullName());
        update.setActorId(actor.getId());
        update.setActorName(actor.getEmail());
        updateRepository.save(update);

        auditLogService.record(incident.getCityId(), actor, "REVIEWER_ASSIGNED",
                "Incident", incident.getId(), Map.of("assignedReviewerEmail", target.getEmail()));

        return saved;
    }

    public Evidence addResolutionEvidence(String incidentId,
                                          MultipartFile photo,
                                          String note,
                                          UserPrincipal reviewer) {
        Incident incident = findIncident(incidentId);
        cityAccessValidator.assertCanAccessCity(reviewer, incident.getCityId());
        StorageService.StoredFile stored = storageService.storeEvidencePhoto(photo);

        Evidence evidence = new Evidence();
        evidence.setCityId(incident.getCityId());
        evidence.setIncidentId(incident.getId());
        evidence.setUploaderId(reviewer.getId());
        evidence.setSanitizedFilename(stored.sanitizedFilename());
        evidence.setOriginalFilename(stored.originalFilename());
        evidence.setContentType(stored.contentType());
        evidence.setSizeBytes(stored.sizeBytes());
        evidence.setSha256Hash(stored.sha256Hash());
        evidence.setEvidenceType("RESOLUTION_PHOTO");
        evidence.setVerified(true);
        evidence.setCaption(note != null && !note.isBlank() ? note.trim() : "Resolution verification evidence");

        Evidence saved = evidenceRepository.save(evidence);
        String resolvedUrl = (stored.publicSafeUrl() != null && !stored.publicSafeUrl().isBlank())
                ? stored.publicSafeUrl()
                : "/api/v1/evidence/" + saved.getId() + "/file";
        saved.setUrl(resolvedUrl);
        saved = evidenceRepository.save(saved);

        IncidentUpdate update = new IncidentUpdate();
        update.setCityId(incident.getCityId());
        update.setIncidentId(incident.getId());
        update.setStatus(incident.getStatus().name());
        update.setNote("Resolution evidence uploaded" + (note != null && !note.isBlank() ? ": " + note.trim() : ""));
        update.setActorId(reviewer.getId());
        update.setActorName(reviewer.getEmail());
        updateRepository.save(update);

        auditLogService.record(incident.getCityId(), reviewer, "RESOLUTION_EVIDENCE_UPLOADED",
                "Incident", incident.getId(), Map.of("evidenceId", saved.getId()));
        return saved;
    }

    public Map<String, Object> getAiAnalytics(String cityId) {
        List<AIAnalysis> analyses = (cityId != null && !cityId.isBlank())
                ? aiAnalysisRepository.findByCityIdOrderByCreatedAtDesc(cityId)
                : aiAnalysisRepository.findAll();
        List<DuplicateSuggestion> suggestions = (cityId != null && !cityId.isBlank())
                ? suggestionRepository.findByCityIdOrderByCreatedAtDesc(cityId)
                : suggestionRepository.findAll();
        List<IncidentReview> reviews = (cityId != null && !cityId.isBlank())
                ? reviewRepository.findByCityIdOrderByCreatedAtDesc(cityId)
                : reviewRepository.findAll();

        long totalAnalyses = analyses.size();
        long completed = analyses.stream().filter(a -> a.getStatus() == AIAnalysisStatus.COMPLETED).count();
        long uncertain = analyses.stream().filter(a -> a.getStatus() == AIAnalysisStatus.UNCERTAIN).count();
        long failedOrUnavailable = analyses.stream()
                .filter(a -> a.getStatus() == AIAnalysisStatus.FAILED || a.getStatus() == AIAnalysisStatus.UNAVAILABLE)
                .count();
        double avgConfidence = analyses.stream()
                .filter(a -> a.getStatus() == AIAnalysisStatus.COMPLETED || a.getStatus() == AIAnalysisStatus.UNCERTAIN)
                .mapToDouble(AIAnalysis::getConfidence)
                .average()
                .orElse(0.0);

        Map<String, Long> categoryCounts = analyses.stream()
                .filter(a -> a.getCategory() != null)
                .collect(Collectors.groupingBy(a -> a.getCategory().name(), Collectors.counting()));

        List<Map<String, Object>> byCategory = categoryCounts.entrySet().stream()
                .map(e -> Map.<String, Object>of("label", e.getKey(), "count", e.getValue()))
                .toList();

        long pendingDuplicates = suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.PENDING).count();
        long acceptedDuplicates = suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.ACCEPTED).count();
        long rejectedDuplicates = suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.REJECTED).count();
        long reversedMerges = suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.REVERSED).count();
        long overrideCount = reviews.stream().filter(r -> "REVIEWER_OVERRIDE".equals(r.getActionType())).count();
        double estimatedTotalCostUsd = analyses.stream().mapToDouble(AIAnalysis::getEstimatedCostUsd).sum();
        String usageCity = (cityId != null && !cityId.isBlank()) ? cityId : "hyd-in";
        int todayUsageCount = aiUsagePolicyService != null ? aiUsagePolicyService.getTodayUsageCount(usageCity) : 0;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", Map.of(
                "totalAnalyses", totalAnalyses,
                "completed", completed,
                "uncertain", uncertain,
                "failedOrUnavailable", failedOrUnavailable,
                "averageConfidence", Math.round(avgConfidence * 100.0) / 100.0,
                "reviewerOverrides", overrideCount,
                "estimatedTotalCostUsd", Math.round(estimatedTotalCostUsd * 10000.0) / 10000.0,
                "todayUsageCount", todayUsageCount
        ));
        result.put("duplicates", Map.of(
                "totalSuggestions", suggestions.size(),
                "pending", pendingDuplicates,
                "accepted", acceptedDuplicates,
                "rejected", rejectedDuplicates,
                "reversed", reversedMerges
        ));
        result.put("byCategory", byCategory);
        result.put("byStatus", List.of(
                Map.of("label", "COMPLETED", "count", completed),
                Map.of("label", "UNCERTAIN", "count", uncertain),
                Map.of("label", "UNAVAILABLE_OR_FAILED", "count", failedOrUnavailable)
        ));
        List<AuditLog> recentLogs = (cityId != null && !cityId.isBlank())
                ? auditLogRepository.findByCityIdOrderByCreatedAtDesc(cityId).stream().limit(20).toList()
                : auditLogRepository.findAll().stream()
                        .sorted((a, b) -> {
                            Instant t1 = a.getCreatedAt() != null ? a.getCreatedAt() : Instant.EPOCH;
                            Instant t2 = b.getCreatedAt() != null ? b.getCreatedAt() : Instant.EPOCH;
                            return t2.compareTo(t1);
                        })
                        .limit(20)
                        .toList();
        result.put("recentAuditLogs", recentLogs);
        return result;
    }

    private void notifyContributors(Incident incident, String title, String message) {
        if (incident.getContributorIds() != null) {
            for (String uid : incident.getContributorIds()) {
                notificationService.notifyUser(
                        incident.getCityId(), uid, title, message, incident.getId(), null);
            }
        }
    }

    private Incident findIncident(String incidentId) {
        return incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + incidentId));
    }

    private SeverityLevel parseSeverity(String priority) {
        if (priority == null || priority.isBlank()) return SeverityLevel.MEDIUM;
        try {
            return SeverityLevel.valueOf(priority.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return SeverityLevel.MEDIUM;
        }
    }
}
