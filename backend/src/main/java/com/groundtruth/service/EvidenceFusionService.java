package com.groundtruth.service;

import com.groundtruth.exception.ConflictException;
import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.DuplicateDecisionStatus;
import com.groundtruth.model.DuplicateSuggestion;
import com.groundtruth.model.Evidence;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentReview;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IncidentUpdate;
import com.groundtruth.model.Report;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.DuplicateSuggestionRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentReviewRepository;
import com.groundtruth.repository.IncidentUpdateRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class EvidenceFusionService {

    private final DuplicateSuggestionRepository suggestionRepository;
    private final IncidentRepository incidentRepository;
    private final ReportRepository reportRepository;
    private final EvidenceRepository evidenceRepository;
    private final IncidentUpdateRepository incidentUpdateRepository;
    private final IncidentReviewRepository incidentReviewRepository;
    private final AIAnalysisRepository aiAnalysisRepository;
    private final PriorityScoringService priorityScoringService;
    private final AuditLogService auditLogService;
    private final CityAccessValidator cityAccessValidator;

    public EvidenceFusionService(DuplicateSuggestionRepository suggestionRepository,
                                 IncidentRepository incidentRepository,
                                 ReportRepository reportRepository,
                                 EvidenceRepository evidenceRepository,
                                 IncidentUpdateRepository incidentUpdateRepository,
                                 IncidentReviewRepository incidentReviewRepository,
                                 AIAnalysisRepository aiAnalysisRepository,
                                 PriorityScoringService priorityScoringService,
                                 AuditLogService auditLogService,
                                 CityAccessValidator cityAccessValidator) {
        this.suggestionRepository = suggestionRepository;
        this.incidentRepository = incidentRepository;
        this.reportRepository = reportRepository;
        this.evidenceRepository = evidenceRepository;
        this.incidentUpdateRepository = incidentUpdateRepository;
        this.incidentReviewRepository = incidentReviewRepository;
        this.aiAnalysisRepository = aiAnalysisRepository;
        this.priorityScoringService = priorityScoringService;
        this.auditLogService = auditLogService;
        this.cityAccessValidator = cityAccessValidator;
    }

    public List<DuplicateSuggestion> getSuggestionsForIncident(String incidentId, UserPrincipal caller) {
        Incident incident = ensureIncidentExists(incidentId);
        if (caller != null) {
            cityAccessValidator.assertCanAccessCity(caller, incident.getCityId());
        }
        return suggestionRepository.findByTargetIncidentIdOrderBySimilarityScoreDesc(incidentId);
    }

    public DuplicateSuggestion reviewSuggestion(String targetIncidentId,
                                                String suggestionId,
                                                String decision,
                                                String note,
                                                UserPrincipal reviewer) {
        Incident target = ensureIncidentExists(targetIncidentId);
        cityAccessValidator.assertCanAccessCity(reviewer, target.getCityId());
        DuplicateSuggestion suggestion = suggestionRepository.findById(suggestionId)
                .orElseThrow(() -> new ResourceNotFoundException("Duplicate suggestion not found: " + suggestionId));

        if (!suggestion.getTargetIncidentId().equals(targetIncidentId)) {
            throw new IllegalArgumentException("Suggestion does not belong to target incident " + targetIncidentId);
        }
        if (suggestion.getStatus() != DuplicateDecisionStatus.PENDING) {
            throw new ConflictException("Duplicate suggestion has already been reviewed: " + suggestion.getStatus());
        }

        String normalizedDecision = decision == null ? "" : decision.trim().toUpperCase();
        suggestion.setReviewedBy(reviewer.getEmail());
        suggestion.setReviewNote(note);
        suggestion.setReviewedAt(Instant.now());

        if ("REJECT".equals(normalizedDecision)) {
            suggestion.setStatus(DuplicateDecisionStatus.REJECTED);
            DuplicateSuggestion saved = suggestionRepository.save(suggestion);
            recordReview(target, reviewer, "DUPLICATE_REJECT", note);
            auditLogService.record(target.getCityId(), reviewer, "DUPLICATE_SUGGESTION_REJECTED",
                    "DuplicateSuggestion", suggestionId,
                    Map.of("targetIncidentId", targetIncidentId, "candidateIncidentId", suggestion.getCandidateIncidentId()));
            return saved;
        }

        if (!"ACCEPT".equals(normalizedDecision)) {
            throw new IllegalArgumentException("Decision must be ACCEPT or REJECT.");
        }

        Incident candidate = ensureIncidentExists(suggestion.getCandidateIncidentId());
        if (candidate.getMergedIntoIncidentId() != null) {
            throw new ConflictException("Candidate incident is already merged into " + candidate.getMergedIntoIncidentId());
        }

        // Preserve all original reports, evidence, and contributor histories
        List<String> movedReportIds = new ArrayList<>(candidate.getReportIds());
        Set<String> mergedReports = new LinkedHashSet<>(target.getReportIds());
        mergedReports.addAll(movedReportIds);
        target.setReportIds(new ArrayList<>(mergedReports));
        target.setReportCount(target.getReportIds().size());

        Set<String> mergedContributors = new LinkedHashSet<>(target.getContributorIds());
        if (candidate.getContributorIds() != null) {
            mergedContributors.addAll(candidate.getContributorIds());
        }
        target.setContributorIds(new ArrayList<>(mergedContributors));

        // Update report pointer to target incident while preserving originalIncidentId
        for (Report report : reportRepository.findAllById(movedReportIds)) {
            if (report.getOriginalIncidentId() == null) {
                report.setOriginalIncidentId(candidate.getId());
            }
            report.setIncidentId(target.getId());
            reportRepository.save(report);
        }

        // Re-link evidence records to target incident without deleting originals
        for (Evidence ev : evidenceRepository.findByIncidentIdOrderByUploadedAtDesc(candidate.getId())) {
            ev.setIncidentId(target.getId());
            evidenceRepository.save(ev);
        }

        String mergeId = "MRG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Incident.FusionRecord record = new Incident.FusionRecord();
        record.setMergeId(mergeId);
        record.setSuggestionId(suggestionId);
        record.setSourceIncidentId(candidate.getId());
        record.setSourceIncidentCode(candidate.getIncidentCode());
        record.setMovedReportIds(movedReportIds);
        record.setMergedBy(reviewer.getEmail());
        record.setMergedAt(Instant.now());
        target.getFusionHistory().add(record);

        candidate.setMergedIntoIncidentId(target.getId());
        candidate.setStatus(IncidentStatus.RESOLVED);
        incidentRepository.save(candidate);

        AIAnalysis latestAnalysis = aiAnalysisRepository.findByIncidentIdOrderByCreatedAtDesc(target.getId())
                .stream().findFirst().orElse(null);
        var assessment = priorityScoringService.calculate(target, latestAnalysis);
        target.setPriorityScore(assessment.score());
        target.setPriority(assessment.recommendedLevel().name());
        target.setPriorityBreakdown(assessment.breakdown());
        incidentRepository.save(target);

        suggestion.setStatus(DuplicateDecisionStatus.ACCEPTED);
        DuplicateSuggestion savedSuggestion = suggestionRepository.save(suggestion);

        IncidentUpdate update = new IncidentUpdate();
        update.setCityId(target.getCityId());
        update.setIncidentId(target.getId());
        update.setStatus(target.getStatus().name());
        update.setNote("Consolidated duplicate incident " + candidate.getIncidentCode()
                + " (" + movedReportIds.size() + " report(s)) [Merge " + mergeId + "]");
        update.setActorId(reviewer.getId());
        update.setActorName(reviewer.getEmail());
        incidentUpdateRepository.save(update);

        recordReview(target, reviewer, "DUPLICATE_ACCEPT", note);
        auditLogService.record(target.getCityId(), reviewer, "EVIDENCE_FUSION_MERGED",
                "Incident", target.getId(),
                Map.of(
                        "mergeId", mergeId,
                        "suggestionId", suggestionId,
                        "sourceIncidentId", candidate.getId(),
                        "movedReportIds", movedReportIds
                ));

        return savedSuggestion;
    }

    public Incident reverseMerge(String targetIncidentId,
                                 String mergeId,
                                 String reason,
                                 UserPrincipal reviewer) {
        Incident target = ensureIncidentExists(targetIncidentId);
        cityAccessValidator.assertCanAccessCity(reviewer, target.getCityId());
        Incident.FusionRecord fusion = target.getFusionHistory().stream()
                .filter(f -> mergeId.equals(f.getMergeId()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Merge record not found: " + mergeId));

        if (fusion.isReversed()) {
            throw new ConflictException("Merge " + mergeId + " has already been reversed.");
        }

        Incident restored = ensureIncidentExists(fusion.getSourceIncidentId());
        restored.setMergedIntoIncidentId(null);
        restored.setStatus(IncidentStatus.SUBMITTED);

        List<String> movedIds = fusion.getMovedReportIds() != null ? fusion.getMovedReportIds() : List.of();
        target.getReportIds().removeAll(movedIds);
        target.setReportCount(Math.max(1, target.getReportIds().size()));

        for (Report report : reportRepository.findAllById(movedIds)) {
            report.setIncidentId(restored.getId());
            reportRepository.save(report);
        }
        for (Evidence ev : evidenceRepository.findByIncidentIdOrderByUploadedAtDesc(target.getId())) {
            if (movedIds.contains(ev.getReportId())) {
                ev.setIncidentId(restored.getId());
                evidenceRepository.save(ev);
            }
        }

        fusion.setReversed(true);
        fusion.setReversedBy(reviewer.getEmail());
        fusion.setReversedAt(Instant.now());
        fusion.setReversalReason(reason);

        // Recompute priority scores on both incidents
        AIAnalysis targetAi = aiAnalysisRepository.findByIncidentIdOrderByCreatedAtDesc(target.getId())
                .stream().findFirst().orElse(null);
        var targetPriority = priorityScoringService.calculate(target, targetAi);
        target.setPriorityScore(targetPriority.score());
        target.setPriority(targetPriority.recommendedLevel().name());
        target.setPriorityBreakdown(targetPriority.breakdown());

        AIAnalysis restoredAi = aiAnalysisRepository.findByIncidentIdOrderByCreatedAtDesc(restored.getId())
                .stream().findFirst().orElse(null);
        var restoredPriority = priorityScoringService.calculate(restored, restoredAi);
        restored.setPriorityScore(restoredPriority.score());
        restored.setPriority(restoredPriority.recommendedLevel().name());
        restored.setPriorityBreakdown(restoredPriority.breakdown());

        incidentRepository.save(restored);
        Incident savedTarget = incidentRepository.save(target);

        if (fusion.getSuggestionId() != null) {
            suggestionRepository.findById(fusion.getSuggestionId()).ifPresent(s -> {
                s.setStatus(DuplicateDecisionStatus.REVERSED);
                s.setReversedBy(reviewer.getEmail());
                s.setReversalNote(reason);
                s.setReversedAt(Instant.now());
                suggestionRepository.save(s);
            });
        }

        IncidentUpdate update = new IncidentUpdate();
        update.setCityId(target.getCityId());
        update.setIncidentId(target.getId());
        update.setStatus(target.getStatus().name());
        update.setNote("Reversed merge " + mergeId + "; restored incident " + restored.getIncidentCode());
        update.setActorId(reviewer.getId());
        update.setActorName(reviewer.getEmail());
        incidentUpdateRepository.save(update);

        recordReview(target, reviewer, "MERGE_REVERSAL", reason);
        auditLogService.record(target.getCityId(), reviewer, "EVIDENCE_FUSION_REVERSED",
                "Incident", target.getId(),
                Map.of("mergeId", mergeId, "restoredIncidentId", restored.getId(), "reason", reason != null ? reason : ""));

        return savedTarget;
    }

    private Incident ensureIncidentExists(String incidentId) {
        return incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + incidentId));
    }

    private void recordReview(Incident incident, UserPrincipal reviewer, String actionType, String notes) {
        IncidentReview review = new IncidentReview();
        review.setIncidentId(incident.getId());
        review.setCityId(incident.getCityId());
        review.setReviewerId(reviewer.getId());
        review.setReviewerEmail(reviewer.getEmail());
        review.setReviewerRole(reviewer.getRole());
        review.setActionType(actionType);
        review.setNotes(notes);
        incidentReviewRepository.save(review);
    }
}
