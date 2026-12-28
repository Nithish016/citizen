package com.groundtruth.service;

import com.groundtruth.config.AppProperties;
import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.AIAnalysisStatus;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.CommunityFeedback;
import com.groundtruth.model.DuplicateDecisionStatus;
import com.groundtruth.model.DuplicateSuggestion;
import com.groundtruth.model.Evidence;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentReview;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Report;
import com.groundtruth.model.Ward;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.CommunityFeedbackRepository;
import com.groundtruth.repository.DuplicateSuggestionRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentReviewRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.repository.WardRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PilotEvaluationService {

    public static final String NOT_ENOUGH_DATA = "NOT ENOUGH DATA";
    public static final int MIN_LABELLED_EVALUATION_SAMPLE = 5;

    private final ReportRepository reportRepository;
    private final IncidentRepository incidentRepository;
    private final WardRepository wardRepository;
    private final AIAnalysisRepository aiAnalysisRepository;
    private final DuplicateSuggestionRepository suggestionRepository;
    private final IncidentReviewRepository reviewRepository;
    private final EvidenceRepository evidenceRepository;
    private final CommunityFeedbackRepository feedbackRepository;
    private final CityAccessValidator cityAccessValidator;
    private final AppProperties appProperties;

    public PilotEvaluationService(ReportRepository reportRepository,
                                  IncidentRepository incidentRepository,
                                  WardRepository wardRepository,
                                  AIAnalysisRepository aiAnalysisRepository,
                                  DuplicateSuggestionRepository suggestionRepository,
                                  IncidentReviewRepository reviewRepository,
                                  EvidenceRepository evidenceRepository,
                                  CommunityFeedbackRepository feedbackRepository,
                                  CityAccessValidator cityAccessValidator,
                                  AppProperties appProperties) {
        this.reportRepository = reportRepository;
        this.incidentRepository = incidentRepository;
        this.wardRepository = wardRepository;
        this.aiAnalysisRepository = aiAnalysisRepository;
        this.suggestionRepository = suggestionRepository;
        this.reviewRepository = reviewRepository;
        this.evidenceRepository = evidenceRepository;
        this.feedbackRepository = feedbackRepository;
        this.cityAccessValidator = cityAccessValidator;
        this.appProperties = appProperties;
    }

    public Map<String, Object> getEvaluationSummary(String cityId,
                                                    Instant fromDate,
                                                    Instant toDate,
                                                    IssueCategory categoryFilter,
                                                    String wardIdFilter,
                                                    IncidentStatus statusFilter,
                                                    UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        String cleanWardFilter = wardIdFilter != null && !wardIdFilter.isBlank() ? wardIdFilter.trim() : null;

        List<Report> rawReports = deduplicateById(
                effectiveCity == null ? reportRepository.findAll() : reportRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity),
                Report::getId);
        List<Incident> rawIncidents = deduplicateById(
                effectiveCity == null ? incidentRepository.findAll() : incidentRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity),
                Incident::getId);
        List<Ward> verifiedWards = effectiveCity == null ? wardRepository.findAll() : wardRepository.findByCityId(effectiveCity);
        List<AIAnalysis> rawAnalyses = deduplicateById(
                effectiveCity == null ? aiAnalysisRepository.findAll() : aiAnalysisRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity),
                AIAnalysis::getId);
        List<DuplicateSuggestion> rawSuggestions = deduplicateById(
                effectiveCity == null ? suggestionRepository.findAll() : suggestionRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity),
                DuplicateSuggestion::getId);
        List<IncidentReview> rawReviews = deduplicateById(
                effectiveCity == null ? reviewRepository.findAll() : reviewRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity),
                IncidentReview::getId);
        List<Evidence> rawEvidence = deduplicateById(
                effectiveCity == null ? evidenceRepository.findAll() : evidenceRepository.findByCityId(effectiveCity),
                Evidence::getId);
        List<CommunityFeedback> rawFeedback = deduplicateById(
                effectiveCity == null ? feedbackRepository.findAll() : feedbackRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity),
                CommunityFeedback::getId);

        long duplicateReportsDropped = 0; // deduplicateById protects against duplicate record IDs

        // Exclude deleted/anonymized invalid reports and merged-shadow incidents to prevent double counting
        long excludedInvalidReports = rawReports.stream().filter(r -> isDeletedOrInvalidReport(r)).count();
        long excludedMergedShadowIncidents = rawIncidents.stream()
                .filter(i -> i.getMergedIntoIncidentId() != null && !i.getMergedIntoIncidentId().isBlank())
                .count();

        Map<String, Incident> canonicalIncidentById = rawIncidents.stream()
                .filter(i -> i.getId() != null)
                .filter(i -> i.getMergedIntoIncidentId() == null || i.getMergedIntoIncidentId().isBlank())
                .collect(Collectors.toMap(Incident::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));

        List<Incident> filteredIncidents = canonicalIncidentById.values().stream()
                .filter(i -> inRange(i.getCreatedAt(), fromDate, toDate))
                .filter(i -> categoryFilter == null || i.getCategory() == categoryFilter)
                .filter(i -> cleanWardFilter == null || cleanWardFilter.equalsIgnoreCase(i.getWardId()))
                .filter(i -> statusFilter == null || i.getStatus() == statusFilter)
                .toList();

        Set<String> filteredIncidentIds = filteredIncidents.stream()
                .map(Incident::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<Report> validReports = rawReports.stream()
                .filter(r -> !isDeletedOrInvalidReport(r))
                .filter(r -> inRange(r.getCreatedAt(), fromDate, toDate))
                .filter(r -> categoryFilter == null || r.getCategory() == categoryFilter)
                .filter(r -> cleanWardFilter == null || cleanWardFilter.equalsIgnoreCase(r.getWardId()))
                .filter(r -> {
                    if (statusFilter == null) {
                        return true;
                    }
                    Incident inc = r.getIncidentId() != null ? canonicalIncidentById.get(r.getIncidentId()) : null;
                    if (inc != null) {
                        return inc.getStatus() == statusFilter;
                    }
                    return statusFilter.name().equalsIgnoreCase(r.getStatus());
                })
                .toList();

        Set<String> validReportIds = validReports.stream().map(Report::getId).collect(Collectors.toSet());

        List<AIAnalysis> filteredAnalyses = rawAnalyses.stream()
                .filter(a -> inRange(a.getCreatedAt(), fromDate, toDate))
                .filter(a -> categoryFilter == null || (a.getCategory() != null && a.getCategory() == AICategory.fromIssueCategory(categoryFilter)))
                .filter(a -> (cleanWardFilter == null && statusFilter == null)
                        || (a.getIncidentId() != null && filteredIncidentIds.contains(a.getIncidentId()))
                        || (a.getReportId() != null && validReportIds.contains(a.getReportId())))
                .toList();

        List<DuplicateSuggestion> filteredSuggestions = rawSuggestions.stream()
                .filter(s -> inRange(s.getCreatedAt(), fromDate, toDate))
                .filter(s -> (categoryFilter == null && cleanWardFilter == null && statusFilter == null)
                        || filteredIncidentIds.contains(s.getTargetIncidentId())
                        || filteredIncidentIds.contains(s.getCandidateIncidentId()))
                .toList();

        List<IncidentReview> filteredReviews = rawReviews.stream()
                .filter(r -> inRange(r.getCreatedAt(), fromDate, toDate))
                .filter(r -> (categoryFilter == null && cleanWardFilter == null && statusFilter == null)
                        || filteredIncidentIds.contains(r.getIncidentId()))
                .toList();

        List<Evidence> filteredEvidence = rawEvidence.stream()
                .filter(e -> (categoryFilter == null && cleanWardFilter == null && statusFilter == null)
                        || validReportIds.contains(e.getReportId())
                        || filteredIncidentIds.contains(e.getIncidentId()))
                .toList();

        List<CommunityFeedback> filteredFeedback = rawFeedback.stream()
                .filter(f -> inRange(f.getCreatedAt(), fromDate, toDate))
                .filter(f -> (categoryFilter == null && cleanWardFilter == null && statusFilter == null)
                        || filteredIncidentIds.contains(f.getIncidentId())
                        || validReportIds.contains(f.getReportId()))
                .toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cityId", effectiveCity != null ? effectiveCity : "ALL");
        out.put("generatedAt", Instant.now().toString());
        out.put("reportingPeriod", Map.of(
                "fromDate", fromDate != null ? fromDate.toString() : "ALL_TIME",
                "toDate", toDate != null ? toDate.toString() : "PRESENT",
                "category", categoryFilter != null ? categoryFilter.name() : "ALL",
                "wardId", cleanWardFilter != null ? cleanWardFilter : "ALL",
                "status", statusFilter != null ? statusFilter.name() : "ALL"
        ));
        out.put("independenceDisclaimer",
                "GroundTruth AI evaluates platform evidence, AI advisory runs, and human reviewer workflow only. No GHMC or external municipal system integration is claimed.");

        out.put("pilotOverview", buildPilotOverview(
                validReports, filteredIncidents, verifiedWards, filteredSuggestions,
                filteredReviews, filteredEvidence));
        out.put("reportQuality", buildReportQuality(
                validReports, filteredIncidents, filteredSuggestions, filteredReviews, filteredEvidence, filteredFeedback));
        out.put("aiEvaluation", buildAiEvaluation(
                filteredAnalyses, filteredIncidents, filteredReviews, filteredFeedback));
        out.put("evidenceFusionEvaluation", buildEvidenceFusionEvaluation(
                filteredSuggestions, filteredIncidents, filteredFeedback));
        out.put("reviewerOperations", buildReviewerOperations(
                filteredIncidents, filteredReviews, filteredEvidence));
        out.put("civicImpact", buildCivicImpact(
                validReports, filteredIncidents, filteredReviews, filteredEvidence, filteredFeedback));
        out.put("dataHygiene", buildDataHygiene(
                duplicateReportsDropped, excludedInvalidReports, excludedMergedShadowIncidents,
                verifiedWards.size(), validReports.size(), filteredIncidents.size()));
        out.put("metricDefinitions", buildMetricDefinitions());
        return out;
    }

    public Map<String, Object> exportEvaluationReport(String cityId,
                                                      Instant fromDate,
                                                      Instant toDate,
                                                      IssueCategory categoryFilter,
                                                      String wardIdFilter,
                                                      IncidentStatus statusFilter,
                                                      UserPrincipal caller) {
        Map<String, Object> export = new LinkedHashMap<>(
                getEvaluationSummary(cityId, fromDate, toDate, categoryFilter, wardIdFilter, statusFilter, caller));
        export.put("piiStripped", true);
        export.put("exportNotice", "Anonymized Phase 16 Hyderabad pilot evaluation export. Personal identifiers, emails, phones, and raw media URLs are excluded.");
        return export;
    }

    private Map<String, Object> buildPilotOverview(List<Report> reports,
                                                   List<Incident> incidents,
                                                   List<Ward> verifiedWards,
                                                   List<DuplicateSuggestion> suggestions,
                                                   List<IncidentReview> reviews,
                                                   List<Evidence> evidenceList) {
        long awaitingReview = incidents.stream()
                .filter(i -> i.getStatus() == IncidentStatus.SUBMITTED
                        || i.getStatus() == IncidentStatus.OPEN
                        || i.getStatus() == IncidentStatus.UNDER_REVIEW)
                .count();

        Set<String> reviewedIncidentIds = reviews.stream()
                .map(IncidentReview::getIncidentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        long reportsReviewed = incidents.stream()
                .filter(i -> reviewedIncidentIds.contains(i.getId())
                        || (i.getStatus() != IncidentStatus.SUBMITTED && i.getStatus() != IncidentStatus.OPEN))
                .count();

        long confirmedDuplicates = suggestions.stream()
                .filter(s -> s.getStatus() == DuplicateDecisionStatus.ACCEPTED)
                .count();

        List<Map<String, Object>> byCategory = reports.stream()
                .filter(r -> r.getCategory() != null)
                .collect(Collectors.groupingBy(r -> r.getCategory().name(), LinkedHashMap::new, Collectors.counting()))
                .entrySet().stream()
                .map(e -> Map.<String, Object>of("category", e.getKey(), "count", e.getValue()))
                .toList();

        Map<String, Ward> verifiedWardByIdOrCode = new HashMap<>();
        for (Ward w : verifiedWards) {
            if (w.getId() != null) verifiedWardByIdOrCode.put(w.getId(), w);
            if (w.getCode() != null) verifiedWardByIdOrCode.put(w.getCode(), w);
        }

        List<Map<String, Object>> byWard = new ArrayList<>();
        if (!verifiedWards.isEmpty()) {
            Map<String, Long> wardCounts = new LinkedHashMap<>();
            for (Report r : reports) {
                Ward matched = r.getWardId() != null ? verifiedWardByIdOrCode.get(r.getWardId()) : null;
                if (matched != null) {
                    String label = (matched.getName() != null ? matched.getName() : matched.getCode())
                            + " (" + matched.getCode() + ")";
                    wardCounts.merge(label, 1L, Long::sum);
                }
            }
            wardCounts.forEach((wardLabel, count) ->
                    byWard.add(Map.of("ward", wardLabel, "count", count)));
        }

        Object avgHoursToFirstReview = computeAverageHoursToFirstReview(incidents, reviews);
        Set<String> incidentsWithResolutionProof = incidentsWithResolutionProofIds(evidenceList);
        long resolvedIncidents = incidents.stream().filter(i -> i.getStatus() == IncidentStatus.RESOLVED).count();
        long evidenceBackedResolved = incidents.stream()
                .filter(i -> i.getStatus() == IncidentStatus.RESOLVED && incidentsWithResolutionProof.contains(i.getId()))
                .count();

        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("totalReportsSubmitted", reports.size());
        overview.put("uniqueCanonicalIncidents", incidents.size());
        overview.put("reportsAwaitingReview", awaitingReview);
        overview.put("reportsReviewed", reportsReviewed);
        overview.put("potentialDuplicateSuggestions", suggestions.size());
        overview.put("humanConfirmedDuplicates", confirmedDuplicates);
        overview.put("reportsByCategory", byCategory);
        overview.put("verifiedWardsConfigured", verifiedWards.size());
        overview.put("reportsByWard", byWard);
        overview.put("wardStatusNote", verifiedWards.isEmpty()
                ? "No verified ward dataset configured yet; unverified ward labels are intentionally withheld."
                : "Calculated strictly against verified ward records.");
        overview.put("averageHoursToFirstReview", avgHoursToFirstReview);
        overview.put("evidenceBackedResolvedCount", evidenceBackedResolved);
        overview.put("evidenceBackedResolutionRate", !incidents.isEmpty()
                ? round1(evidenceBackedResolved * 100.0 / incidents.size())
                : NOT_ENOUGH_DATA);
        overview.put("resolvedIncidentsWithoutProofCount", Math.max(0L, resolvedIncidents - evidenceBackedResolved));
        return overview;
    }

    private Map<String, Object> buildReportQuality(List<Report> reports,
                                                   List<Incident> incidents,
                                                   List<DuplicateSuggestion> suggestions,
                                                   List<IncidentReview> reviews,
                                                   List<Evidence> evidenceList,
                                                   List<CommunityFeedback> feedbacks) {
        long rejectedCount = incidents.stream().filter(i -> i.getStatus() == IncidentStatus.REJECTED).count();
        long incompleteReports = reports.stream().filter(r ->
                r.getDescription() == null || r.getDescription().trim().length() < 15
                        || r.getLocation() == null
                        || (r.getEvidenceIds() == null || r.getEvidenceIds().isEmpty())).count();

        Set<String> reportIdsWithUsableEvidence = evidenceList.stream()
                .filter(e -> e.getSha256Hash() != null && !e.getSha256Hash().isBlank() && e.getSizeBytes() > 0)
                .map(Evidence::getReportId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        long missingOrUnusableEvidence = reports.stream()
                .filter(r -> !reportIdsWithUsableEvidence.contains(r.getId()))
                .count();

        long validLocationReports = reports.stream().filter(r ->
                r.getLocation() != null
                        && (r.getLocation().getX() != 0.0 || r.getLocation().getY() != 0.0)
                        && r.getLocation().getY() >= -90 && r.getLocation().getY() <= 90
                        && r.getLocation().getX() >= -180 && r.getLocation().getX() <= 180).count();

        long incorrectLocationFlags = feedbacks.stream()
                .filter(f -> "INCORRECT_LOCATION".equalsIgnoreCase(f.getFeedbackType()))
                .count();
        long reviewerOverrides = reviews.stream()
                .filter(r -> "REVIEWER_OVERRIDE".equals(r.getActionType()) || "OVERRIDE_CLASSIFICATION".equals(r.getActionType()))
                .count();
        long incorrectCategoryFeedback = feedbacks.stream()
                .filter(f -> "INCORRECT_AI".equalsIgnoreCase(f.getFeedbackType()))
                .count();

        long acceptedDup = suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.ACCEPTED).count();
        long rejectedDup = suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.REJECTED).count();
        long reviewedDupTotal = acceptedDup + rejectedDup;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sampleSizeReports", reports.size());
        out.put("sampleSizeIncidents", incidents.size());
        out.put("validCivicReportPercentage", !incidents.isEmpty()
                ? round1((incidents.size() - rejectedCount) * 100.0 / incidents.size())
                : NOT_ENOUGH_DATA);
        out.put("incompleteReportPercentage", !reports.isEmpty()
                ? round1(incompleteReports * 100.0 / reports.size())
                : NOT_ENOUGH_DATA);
        out.put("incompleteSubmissionsCount", incompleteReports);
        out.put("missingOrUnusableEvidenceCount", missingOrUnusableEvidence);
        out.put("evidenceQualityPercentage", !reports.isEmpty()
                ? round1((reports.size() - missingOrUnusableEvidence) * 100.0 / reports.size())
                : NOT_ENOUGH_DATA);
        out.put("locationAccuracyPercentage", !reports.isEmpty()
                ? round1(validLocationReports * 100.0 / reports.size())
                : NOT_ENOUGH_DATA);
        out.put("incorrectLocationFeedbackCount", incorrectLocationFlags);
        out.put("incorrectCategorySuggestionsCount", reviewerOverrides + incorrectCategoryFeedback);
        out.put("reviewerCorrectionRate", !incidents.isEmpty()
                ? round1(reviewerOverrides * 100.0 / incidents.size())
                : NOT_ENOUGH_DATA);
        out.put("duplicateSuggestionAccuracyPercentage", reviewedDupTotal > 0
                ? round1(acceptedDup * 100.0 / reviewedDupTotal)
                : NOT_ENOUGH_DATA);
        return out;
    }

    private Map<String, Object> buildAiEvaluation(List<AIAnalysis> analyses,
                                                  List<Incident> incidents,
                                                  List<IncidentReview> reviews,
                                                  List<CommunityFeedback> feedbacks) {
        long completed = analyses.stream().filter(a -> a.getStatus() == AIAnalysisStatus.COMPLETED).count();
        long uncertain = analyses.stream().filter(a -> a.getStatus() == AIAnalysisStatus.UNCERTAIN).count();
        long unavailable = analyses.stream()
                .filter(a -> a.getStatus() == AIAnalysisStatus.FAILED || a.getStatus() == AIAnalysisStatus.UNAVAILABLE)
                .count();
        long withVisibleEvidence = analyses.stream()
                .filter(a -> a.getVisibleEvidence() != null && !a.getVisibleEvidence().isEmpty())
                .count();

        Object avgConfidence = (completed + uncertain) > 0
                ? round3(analyses.stream()
                        .filter(a -> a.getStatus() == AIAnalysisStatus.COMPLETED || a.getStatus() == AIAnalysisStatus.UNCERTAIN)
                        .mapToDouble(AIAnalysis::getConfidence)
                        .average().orElse(0.0))
                : NOT_ENOUGH_DATA;

        // Ground truth comes strictly from human-verified or reviewer-overridden incidents
        Map<String, AICategory> humanTruthByIncident = new LinkedHashMap<>();
        Set<String> reviewedIncIds = reviews.stream()
                .map(IncidentReview::getIncidentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        for (Incident inc : incidents) {
            if (inc.getId() != null && inc.getCategory() != null
                    && (inc.isVerified() || reviewedIncIds.contains(inc.getId()))) {
                humanTruthByIncident.put(inc.getId(), AICategory.fromIssueCategory(inc.getCategory()));
            }
        }

        // Latest completed AI classification per incident that has a human ground-truth label
        Map<String, AIAnalysis> latestCompletedByIncident = new LinkedHashMap<>();
        for (AIAnalysis a : analyses) {
            if (a.getIncidentId() != null
                    && a.getStatus() == AIAnalysisStatus.COMPLETED
                    && a.getCategory() != null
                    && humanTruthByIncident.containsKey(a.getIncidentId())) {
                latestCompletedByIncident.putIfAbsent(a.getIncidentId(), a);
            }
        }

        int labelledPairs = latestCompletedByIncident.size();
        boolean sufficientSample = labelledPairs >= MIN_LABELLED_EVALUATION_SAMPLE;

        Map<AICategory, Integer> tp = new EnumMap<>(AICategory.class);
        Map<AICategory, Integer> fp = new EnumMap<>(AICategory.class);
        Map<AICategory, Integer> fn = new EnumMap<>(AICategory.class);
        Map<AICategory, Integer> support = new EnumMap<>(AICategory.class);

        for (Map.Entry<String, AIAnalysis> entry : latestCompletedByIncident.entrySet()) {
            AICategory predicted = entry.getValue().getCategory();
            AICategory actual = humanTruthByIncident.get(entry.getKey());
            support.merge(actual, 1, Integer::sum);
            if (predicted == actual) {
                tp.merge(actual, 1, Integer::sum);
            } else {
                fp.merge(predicted, 1, Integer::sum);
                fn.merge(actual, 1, Integer::sum);
            }
        }

        List<Map<String, Object>> perCategoryMetrics = new ArrayList<>();
        for (AICategory cat : AICategory.values()) {
            int cTp = tp.getOrDefault(cat, 0);
            int cFp = fp.getOrDefault(cat, 0);
            int cFn = fn.getOrDefault(cat, 0);
            int cSupport = support.getOrDefault(cat, 0);
            if (cTp == 0 && cFp == 0 && cFn == 0 && cSupport == 0) {
                continue;
            }
            Object precision = (sufficientSample && (cTp + cFp) > 0) ? round3((double) cTp / (cTp + cFp)) : NOT_ENOUGH_DATA;
            Object recall = (sufficientSample && (cTp + cFn) > 0) ? round3((double) cTp / (cTp + cFn)) : NOT_ENOUGH_DATA;
            Object f1 = (precision instanceof Double p && recall instanceof Double r && (p + r) > 0)
                    ? round3(2.0 * p * r / (p + r))
                    : NOT_ENOUGH_DATA;
            perCategoryMetrics.add(Map.of(
                    "category", cat.name(),
                    "support", cSupport,
                    "truePositives", cTp,
                    "falsePositives", cFp,
                    "falseNegatives", cFn,
                    "precision", precision,
                    "recall", recall,
                    "f1", f1
            ));
        }

        long citizenAiCorrectionReports = feedbacks.stream()
                .filter(f -> "INCORRECT_AI".equalsIgnoreCase(f.getFeedbackType()))
                .count();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalAnalyses", analyses.size());
        out.put("completedAnalyses", completed);
        out.put("uncertainAnalyses", uncertain);
        out.put("unavailableOrFailedAnalyses", unavailable);
        out.put("analysesWithVisibleEvidence", withVisibleEvidence);
        out.put("averageModelConfidence", avgConfidence);
        out.put("confidenceDisclaimer",
                "AI confidence scores reflect uncalibrated model output and are NEVER equivalent to verified accuracy or official priority.");
        out.put("humanLabelledSampleSize", labelledPairs);
        out.put("minimumRequiredSampleSize", MIN_LABELLED_EVALUATION_SAMPLE);
        out.put("sampleAdequateForPrF1", sufficientSample);
        out.put("sampleLimitationNote", sufficientSample
                ? "Metrics reflect only incidents verified or explicitly reviewed by humans within the active filter window."
                : "NOT ENOUGH DATA: Requires at least " + MIN_LABELLED_EVALUATION_SAMPLE + " human-labelled AI pairs before computing Precision, Recall, and F1.");
        out.put("citizenReportedAiErrors", citizenAiCorrectionReports);
        out.put("classificationMetricsByCategory", perCategoryMetrics);
        return out;
    }

    private Map<String, Object> buildEvidenceFusionEvaluation(List<DuplicateSuggestion> suggestions,
                                                              List<Incident> incidents,
                                                              List<CommunityFeedback> feedbacks) {
        long truePositives = suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.ACCEPTED).count();
        long falsePositives = suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.REJECTED).count();
        long pendingSuggestions = suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.PENDING).count();
        long reviewedTotal = truePositives + falsePositives;

        long reversedMerges = incidents.stream()
                .filter(i -> i.getFusionHistory() != null)
                .flatMap(i -> i.getFusionHistory().stream())
                .filter(Incident.FusionRecord::isReversed)
                .count();
        long citizenMissedDuplicateFlags = feedbacks.stream()
                .filter(f -> "DUPLICATE_REPORT".equalsIgnoreCase(f.getFeedbackType()))
                .count();

        String imgSimProvider = appProperties.getAi().getImageSimilarityProvider();
        boolean imageSimilarityActive = imgSimProvider != null
                && !imgSimProvider.isBlank()
                && !"none".equalsIgnoreCase(imgSimProvider.trim());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalSuggestionsEvaluated", suggestions.size());
        out.put("pendingSuggestions", pendingSuggestions);
        out.put("humanConfirmedDuplicatesTruePositives", truePositives);
        out.put("falsePositiveSuggestions", falsePositives);
        out.put("falsePositiveRatePercentage", reviewedTotal > 0 ? round1(falsePositives * 100.0 / reviewedTotal) : NOT_ENOUGH_DATA);
        out.put("falseNegativeDuplicateFlags", citizenMissedDuplicateFlags);
        out.put("reversedMergesCount", reversedMerges);
        out.put("autoMergeEnabled", false);
        out.put("originalReportsPreserved", true);
        out.put("signalsUsed", Map.of(
                "geographicDistance", true,
                "categorySimilarity", true,
                "descriptionSimilarity", true,
                "imageSimilarityConfigured", imageSimilarityActive,
                "imageSimilarityProvider", imgSimProvider != null ? imgSimProvider : "none"
        ));
        return out;
    }

    private Map<String, Object> buildReviewerOperations(List<Incident> incidents,
                                                        List<IncidentReview> reviews,
                                                        List<Evidence> evidenceList) {
        long pendingQueue = incidents.stream()
                .filter(i -> i.getStatus() != IncidentStatus.RESOLVED && i.getStatus() != IncidentStatus.REJECTED)
                .count();

        Object avgFirstReviewHrs = computeAverageHoursToFirstReview(incidents, reviews);

        List<Double> completionHours = new ArrayList<>();
        for (Incident inc : incidents) {
            if ((inc.getStatus() == IncidentStatus.RESOLVED || inc.getStatus() == IncidentStatus.REJECTED)
                    && inc.getCreatedAt() != null
                    && inc.getUpdatedAt() != null
                    && !inc.getUpdatedAt().isBefore(inc.getCreatedAt())) {
                completionHours.add(Duration.between(inc.getCreatedAt(), inc.getUpdatedAt()).toMinutes() / 60.0);
            }
        }
        Object avgCompletionHrs = completionHours.isEmpty()
                ? NOT_ENOUGH_DATA
                : round1(completionHours.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));

        long reviewerCorrections = reviews.stream()
                .filter(r -> "REVIEWER_OVERRIDE".equals(r.getActionType()) || "OVERRIDE_CLASSIFICATION".equals(r.getActionType()))
                .count();

        long reopenedCount = incidents.stream()
                .filter(i -> i.getFusionHistory() != null && i.getFusionHistory().stream().anyMatch(Incident.FusionRecord::isReversed))
                .count()
                + reviews.stream().filter(r -> "REOPENED".equalsIgnoreCase(r.getActionType())).count();

        long resolutionEvidenceCount = evidenceList.stream()
                .filter(e -> "RESOLUTION_PROOF".equalsIgnoreCase(e.getEvidenceType()))
                .count();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalPendingQueue", pendingQueue);
        out.put("averageHoursToFirstReview", avgFirstReviewHrs);
        out.put("averageReviewCompletionHours", avgCompletionHrs);
        out.put("reviewerCorrectionCount", reviewerCorrections);
        out.put("reviewerCorrectionRate", !incidents.isEmpty()
                ? round1(reviewerCorrections * 100.0 / incidents.size())
                : NOT_ENOUGH_DATA);
        out.put("reopenedIncidentsCount", reopenedCount);
        out.put("evidenceBackedStatusUpdatesCount", resolutionEvidenceCount);
        out.put("publicRankingDisabled", true);
        out.put("fairnessNotice",
                "Queue metrics monitor operational capacity and case complexity. Individual reviewers are never ranked publicly.");
        return out;
    }

    private Map<String, Object> buildCivicImpact(List<Report> reports,
                                                 List<Incident> incidents,
                                                 List<IncidentReview> reviews,
                                                 List<Evidence> evidenceList,
                                                 List<CommunityFeedback> feedbacks) {
        Set<String> acknowledgedIncidentIds = reviews.stream()
                .map(IncidentReview::getIncidentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        long reportsAcknowledged = reports.stream()
                .filter(r -> (r.getIncidentId() != null && acknowledgedIncidentIds.contains(r.getIncidentId()))
                        || !"SUBMITTED".equalsIgnoreCase(r.getStatus()))
                .count();

        long independentlyConfirmed = incidents.stream().filter(Incident::isVerified).count();

        Set<String> resolutionProofIncidentIds = incidentsWithResolutionProofIds(evidenceList);
        long resolvedWithProof = incidents.stream()
                .filter(i -> i.getStatus() == IncidentStatus.RESOLVED && resolutionProofIncidentIds.contains(i.getId()))
                .count();
        long resolvedWithoutProof = incidents.stream()
                .filter(i -> i.getStatus() == IncidentStatus.RESOLVED && !resolutionProofIncidentIds.contains(i.getId()))
                .count();

        long awaitingExternalAction = incidents.stream()
                .filter(i -> i.getStatus() == IncidentStatus.CONFIRMED
                        || i.getStatus() == IncidentStatus.ASSIGNED
                        || i.getStatus() == IncidentStatus.IN_PROGRESS)
                .count();

        List<Integer> ratings = feedbacks.stream()
                .map(CommunityFeedback::getRating)
                .filter(Objects::nonNull)
                .toList();
        Object avgSatisfaction = ratings.isEmpty()
                ? NOT_ENOUGH_DATA
                : round2(ratings.stream().mapToInt(Integer::intValue).average().orElse(0.0));

        Map<String, Long> feedbackByType = feedbacks.stream()
                .collect(Collectors.groupingBy(
                        f -> f.getFeedbackType() != null ? f.getFeedbackType() : "SUGGESTION",
                        LinkedHashMap::new,
                        Collectors.counting()));
        long moderatedFeedback = feedbacks.stream()
                .filter(f -> !"OPEN".equalsIgnoreCase(f.getAdminStatus()))
                .count();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("reportsAcknowledged", reportsAcknowledged);
        out.put("incidentsIndependentlyConfirmed", independentlyConfirmed);
        out.put("incidentsWithDocumentedResolutionEvidence", resolvedWithProof);
        out.put("resolvedWithoutProofCount", resolvedWithoutProof);
        out.put("incidentsAwaitingExternalAuthorityAction", awaitingExternalAction);
        out.put("averageCitizenSatisfactionRating", avgSatisfaction);
        out.put("satisfactionRatingSampleSize", ratings.size());
        out.put("totalCitizenFeedbackCount", feedbacks.size());
        out.put("moderatedFeedbackCount", moderatedFeedback);
        out.put("feedbackByType", feedbackByType);
        out.put("impactDisclaimer",
                "Verified incidents reflect independent GroundTruth AI human review. A report is counted as fixed ONLY when documented resolution evidence exists; municipal action remains external.");
        return out;
    }

    private Map<String, Object> buildDataHygiene(long duplicateReportsDropped,
                                                 long excludedInvalidReports,
                                                 long excludedMergedShadowIncidents,
                                                 int verifiedWardsCount,
                                                 int cleanReportsIncluded,
                                                 int canonicalIncidentsIncluded) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("duplicateIdsRemoved", duplicateReportsDropped);
        out.put("excludedInvalidOrAnonymizedReports", excludedInvalidReports);
        out.put("excludedMergedShadowIncidents", excludedMergedShadowIncidents);
        out.put("verifiedWardsRegistered", verifiedWardsCount);
        out.put("cleanReportsCounted", cleanReportsIncluded);
        out.put("canonicalIncidentsCounted", canonicalIncidentsIncluded);
        out.put("piiExcluded", true);
        out.put("cityIsolationEnforced", true);
        return out;
    }

    private Map<String, String> buildMetricDefinitions() {
        Map<String, String> defs = new LinkedHashMap<>();
        defs.put("validCivicReportPercentage", "(Canonical non-rejected incidents / Total canonical incidents) * 100.");
        defs.put("incompleteReportPercentage", "(Reports missing >=15-char description, location, or evidence attachment / Clean reports) * 100.");
        defs.put("evidenceBackedResolutionRate", "(Canonical RESOLVED incidents with >=1 RESOLUTION_PROOF evidence record / Total canonical incidents) * 100.");
        defs.put("averageHoursToFirstReview", "Mean elapsed hours between canonical incident createdAt and earliest human IncidentReview createdAt.");
        defs.put("aiPrecisionRecallF1", "Computed per AICategory strictly against human-verified/reviewed incidents; returns NOT ENOUGH DATA below " + MIN_LABELLED_EVALUATION_SAMPLE + " labelled samples.");
        defs.put("evidenceFusionFalsePositiveRate", "(Human-REJECTED duplicate suggestions / All human-reviewed duplicate suggestions) * 100.");
        defs.put("duplicateExclusionRule", "Deduplicated by document ID; merged duplicate shadow incidents (mergedIntoIncidentId != null) and deleted/anonymized reports are excluded from denominators.");
        return defs;
    }

    private Object computeAverageHoursToFirstReview(List<Incident> incidents, List<IncidentReview> reviews) {
        Map<String, Instant> firstReviewByIncident = new HashMap<>();
        for (IncidentReview rev : reviews) {
            if (rev.getIncidentId() != null && rev.getCreatedAt() != null) {
                firstReviewByIncident.merge(rev.getIncidentId(), rev.getCreatedAt(), (a, b) -> a.isBefore(b) ? a : b);
            }
        }
        List<Double> hoursList = new ArrayList<>();
        for (Incident inc : incidents) {
            Instant firstRev = firstReviewByIncident.get(inc.getId());
            if (inc.getCreatedAt() != null && firstRev != null && !firstRev.isBefore(inc.getCreatedAt())) {
                hoursList.add(Duration.between(inc.getCreatedAt(), firstRev).toMinutes() / 60.0);
            }
        }
        if (hoursList.isEmpty()) {
            return NOT_ENOUGH_DATA;
        }
        return round1(hoursList.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));
    }

    private Set<String> incidentsWithResolutionProofIds(List<Evidence> evidenceList) {
        return evidenceList.stream()
                .filter(e -> "RESOLUTION_PROOF".equalsIgnoreCase(e.getEvidenceType()) && e.getIncidentId() != null)
                .map(Evidence::getIncidentId)
                .collect(Collectors.toSet());
    }

    private boolean isDeletedOrInvalidReport(Report r) {
        if (r == null || r.getId() == null) {
            return true;
        }
        String status = r.getStatus() != null ? r.getStatus().trim().toUpperCase() : "";
        return "DELETED".equals(status) || "ANONYMIZED".equals(status) || "INVALID".equals(status);
    }

    private boolean inRange(Instant ts, Instant from, Instant to) {
        if (ts == null) {
            return from == null && to == null;
        }
        if (from != null && ts.isBefore(from)) {
            return false;
        }
        return to == null || !ts.isAfter(to);
    }

    private <T> List<T> deduplicateById(Collection<T> source, Function<T, String> idFn) {
        Map<String, T> unique = new LinkedHashMap<>();
        int anonCounter = 0;
        for (T item : source) {
            if (item == null) continue;
            String id = idFn.apply(item);
            String key = (id != null && !id.isBlank()) ? id : "__null_" + (anonCounter++);
            unique.putIfAbsent(key, item);
        }
        return new ArrayList<>(unique.values());
    }

    private double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
