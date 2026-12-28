package com.groundtruth.service;

import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.AIAnalysisStatus;
import com.groundtruth.model.AuditLog;
import com.groundtruth.model.CommunityFeedback;
import com.groundtruth.model.DuplicateDecisionStatus;
import com.groundtruth.model.DuplicateSuggestion;
import com.groundtruth.model.Evidence;
import com.groundtruth.model.ImprovementTask;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentReview;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.PilotCampaign;
import com.groundtruth.model.PrivacyRequest;
import com.groundtruth.model.Report;
import com.groundtruth.model.User;
import com.groundtruth.model.Ward;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.AuditLogRepository;
import com.groundtruth.repository.CommunityFeedbackRepository;
import com.groundtruth.repository.DuplicateSuggestionRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.ImprovementTaskRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentReviewRepository;
import com.groundtruth.repository.PilotCampaignRepository;
import com.groundtruth.repository.PrivacyRequestRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.repository.UserRepository;
import com.groundtruth.repository.WardRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PilotOperationsService {

    public static final String NOT_ENOUGH_DATA = "NOT ENOUGH DATA";

    private final PilotCampaignRepository pilotRepository;
    private final WardRepository wardRepository;
    private final ReportRepository reportRepository;
    private final IncidentRepository incidentRepository;
    private final EvidenceRepository evidenceRepository;
    private final AIAnalysisRepository aiAnalysisRepository;
    private final DuplicateSuggestionRepository suggestionRepository;
    private final IncidentReviewRepository reviewRepository;
    private final CommunityFeedbackRepository feedbackRepository;
    private final ImprovementTaskRepository improvementRepository;
    private final UserRepository userRepository;
    private final PrivacyRequestRepository privacyRequestRepository;
    private final AuditLogRepository auditLogRepository;
    private final AuditLogService auditLogService;
    private final CityAccessValidator cityAccessValidator;
    private final MonitoringService monitoringService;

    public PilotOperationsService(PilotCampaignRepository pilotRepository,
                                  WardRepository wardRepository,
                                  ReportRepository reportRepository,
                                  IncidentRepository incidentRepository,
                                  EvidenceRepository evidenceRepository,
                                  AIAnalysisRepository aiAnalysisRepository,
                                  DuplicateSuggestionRepository suggestionRepository,
                                  IncidentReviewRepository reviewRepository,
                                  CommunityFeedbackRepository feedbackRepository,
                                  ImprovementTaskRepository improvementRepository,
                                  UserRepository userRepository,
                                  PrivacyRequestRepository privacyRequestRepository,
                                  AuditLogRepository auditLogRepository,
                                  AuditLogService auditLogService,
                                  CityAccessValidator cityAccessValidator,
                                  MonitoringService monitoringService) {
        this.pilotRepository = pilotRepository;
        this.wardRepository = wardRepository;
        this.reportRepository = reportRepository;
        this.incidentRepository = incidentRepository;
        this.evidenceRepository = evidenceRepository;
        this.aiAnalysisRepository = aiAnalysisRepository;
        this.suggestionRepository = suggestionRepository;
        this.reviewRepository = reviewRepository;
        this.feedbackRepository = feedbackRepository;
        this.improvementRepository = improvementRepository;
        this.userRepository = userRepository;
        this.privacyRequestRepository = privacyRequestRepository;
        this.auditLogRepository = auditLogRepository;
        this.auditLogService = auditLogService;
        this.cityAccessValidator = cityAccessValidator;
        this.monitoringService = monitoringService;
    }

    public List<PilotCampaign> listPilots(String cityId, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        return effectiveCity == null
                ? pilotRepository.findAll()
                : pilotRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
    }

    public PilotCampaign createPilot(String cityId,
                                     String name,
                                     String description,
                                     Instant startDate,
                                     Instant endDate,
                                     boolean registrationOpen,
                                     List<String> wardIds,
                                     List<String> invitedEmails,
                                     List<String> reviewerEmails,
                                     UserPrincipal actor) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(actor, cityId);
        if (effectiveCity == null || effectiveCity.isBlank()) {
            throw new IllegalArgumentException("cityId is required to create a pilot campaign.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Pilot campaign name is required.");
        }
        List<String> verifiedWards = validateCityWards(effectiveCity, wardIds);

        PilotCampaign campaign = new PilotCampaign();
        campaign.setCityId(effectiveCity);
        campaign.setName(name.trim());
        campaign.setDescription(description != null ? description.trim() : "");
        campaign.setStartDate(startDate);
        campaign.setEndDate(endDate);
        campaign.setRegistrationOpen(registrationOpen);
        campaign.setActive(true);
        campaign.setParticipatingWardIds(verifiedWards);
        campaign.setInvitedEmails(cleanEmails(invitedEmails));
        campaign.setAssignedReviewerEmails(cleanEmails(reviewerEmails));
        campaign.setCreatedBy(actor.getEmail());

        PilotCampaign saved = pilotRepository.save(campaign);
        auditLogService.record(effectiveCity, actor, "PILOT_CAMPAIGN_CREATED",
                "PilotCampaign", saved.getId(), Map.of("name", saved.getName(), "wards", verifiedWards.size()));
        return saved;
    }

    public PilotCampaign updatePilot(String pilotId,
                                     Boolean registrationOpen,
                                     Boolean active,
                                     Instant startDate,
                                     Instant endDate,
                                     List<String> wardIds,
                                     List<String> invitedEmails,
                                     List<String> reviewerEmails,
                                     UserPrincipal actor) {
        PilotCampaign campaign = pilotRepository.findById(pilotId)
                .orElseThrow(() -> new ResourceNotFoundException("Pilot campaign not found: " + pilotId));
        cityAccessValidator.assertCanAccessCity(actor, campaign.getCityId());

        if (registrationOpen != null) campaign.setRegistrationOpen(registrationOpen);
        if (active != null) campaign.setActive(active);
        if (startDate != null) campaign.setStartDate(startDate);
        if (endDate != null) campaign.setEndDate(endDate);
        if (wardIds != null) campaign.setParticipatingWardIds(validateCityWards(campaign.getCityId(), wardIds));
        if (invitedEmails != null) campaign.setInvitedEmails(cleanEmails(invitedEmails));
        if (reviewerEmails != null) campaign.setAssignedReviewerEmails(cleanEmails(reviewerEmails));

        PilotCampaign saved = pilotRepository.save(campaign);
        auditLogService.record(campaign.getCityId(), actor, "PILOT_CAMPAIGN_UPDATED",
                "PilotCampaign", saved.getId(), Map.of("registrationOpen", saved.isRegistrationOpen(), "active", saved.isActive()));
        return saved;
    }

    private List<String> validateCityWards(String cityId, List<String> requestedWardIds) {
        if (requestedWardIds == null || requestedWardIds.isEmpty()) {
            return new ArrayList<>();
        }
        Set<String> validWardIds = wardRepository.findByCityId(cityId).stream()
                .map(Ward::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<String> result = new ArrayList<>();
        for (String wId : requestedWardIds) {
            if (wId != null && !wId.isBlank()) {
                if (!validWardIds.contains(wId.trim())) {
                    throw new IllegalArgumentException("Ward '" + wId + "' is not a verified configured ward in city " + cityId);
                }
                result.add(wId.trim());
            }
        }
        return result;
    }

    private List<String> cleanEmails(List<String> items) {
        if (items == null) return new ArrayList<>();
        return items.stream()
                .filter(Objects::nonNull)
                .map(s -> s.trim().toLowerCase())
                .filter(s -> !s.isBlank())
                .distinct()
                .toList();
    }

    public Map<String, Object> getReportQualityMetrics(String cityId, UserPrincipal caller) {
        return getReportQualityMetrics(cityId, null, null, null, null, null, caller);
    }

    public Map<String, Object> getReportQualityMetrics(String cityId,
                                                     Instant fromDate,
                                                     Instant toDate,
                                                     IssueCategory categoryFilter,
                                                     String wardIdFilter,
                                                     IncidentStatus statusFilter,
                                                     UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        String cleanWard = wardIdFilter != null && !wardIdFilter.isBlank() ? wardIdFilter.trim() : null;

        List<Incident> canonicalIncidents = (effectiveCity == null
                ? incidentRepository.findAll()
                : incidentRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity)).stream()
                .filter(i -> i.getMergedIntoIncidentId() == null || i.getMergedIntoIncidentId().isBlank())
                .filter(i -> inTimeWindow(i.getCreatedAt(), fromDate, toDate))
                .filter(i -> categoryFilter == null || i.getCategory() == categoryFilter)
                .filter(i -> cleanWard == null || cleanWard.equalsIgnoreCase(i.getWardId()))
                .filter(i -> statusFilter == null || i.getStatus() == statusFilter)
                .toList();

        Set<String> incidentIds = canonicalIncidents.stream()
                .map(Incident::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<String, IncidentStatus> statusByIncidentId = new LinkedHashMap<>();
        for (Incident inc : canonicalIncidents) {
            if (inc.getId() != null) {
                statusByIncidentId.put(inc.getId(), inc.getStatus());
            }
        }

        List<Report> reports = (effectiveCity == null
                ? reportRepository.findAll()
                : reportRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity)).stream()
                .filter(r -> !isDeletedOrInvalid(r))
                .filter(r -> inTimeWindow(r.getCreatedAt(), fromDate, toDate))
                .filter(r -> categoryFilter == null || r.getCategory() == categoryFilter)
                .filter(r -> cleanWard == null || cleanWard.equalsIgnoreCase(r.getWardId()))
                .filter(r -> {
                    if (statusFilter == null) return true;
                    IncidentStatus st = r.getIncidentId() != null ? statusByIncidentId.get(r.getIncidentId()) : null;
                    return st != null ? st == statusFilter : statusFilter.name().equalsIgnoreCase(r.getStatus());
                })
                .toList();

        Set<String> reportIds = reports.stream().map(Report::getId).filter(Objects::nonNull).collect(Collectors.toSet());
        boolean scopedByDimension = categoryFilter != null || cleanWard != null || statusFilter != null;

        List<AIAnalysis> analyses = (effectiveCity == null
                ? aiAnalysisRepository.findAll()
                : aiAnalysisRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity)).stream()
                .filter(a -> inTimeWindow(a.getCreatedAt(), fromDate, toDate))
                .filter(a -> !scopedByDimension || incidentIds.contains(a.getIncidentId()) || reportIds.contains(a.getReportId()))
                .toList();
        List<DuplicateSuggestion> suggestions = (effectiveCity == null
                ? suggestionRepository.findAll()
                : suggestionRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity)).stream()
                .filter(s -> inTimeWindow(s.getCreatedAt(), fromDate, toDate))
                .filter(s -> !scopedByDimension || incidentIds.contains(s.getTargetIncidentId()) || incidentIds.contains(s.getCandidateIncidentId()))
                .toList();
        List<IncidentReview> reviews = (effectiveCity == null
                ? reviewRepository.findAll()
                : reviewRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity)).stream()
                .filter(r -> inTimeWindow(r.getCreatedAt(), fromDate, toDate))
                .filter(r -> !scopedByDimension || incidentIds.contains(r.getIncidentId()))
                .toList();
        List<Evidence> evidenceList = (effectiveCity == null
                ? evidenceRepository.findAll()
                : evidenceRepository.findByCityId(effectiveCity)).stream()
                .filter(e -> !scopedByDimension || reportIds.contains(e.getReportId()) || incidentIds.contains(e.getIncidentId()))
                .toList();
        List<CommunityFeedback> feedbacks = (effectiveCity == null
                ? feedbackRepository.findAll()
                : feedbackRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity)).stream()
                .filter(f -> inTimeWindow(f.getCreatedAt(), fromDate, toDate))
                .filter(f -> !scopedByDimension || incidentIds.contains(f.getIncidentId()) || reportIds.contains(f.getReportId()))
                .toList();

        long totalReports = reports.size();
        long totalIncidents = canonicalIncidents.size();
        long rejectedCount = canonicalIncidents.stream().filter(i -> i.getStatus() == IncidentStatus.REJECTED).count();
        long incompleteReports = reports.stream().filter(r ->
                r.getDescription() == null || r.getDescription().trim().length() < 15
                        || r.getLocation() == null
                        || (r.getEvidenceIds() == null || r.getEvidenceIds().isEmpty())).count();

        Set<String> reportIdsWithValidEvidence = evidenceList.stream()
                .filter(e -> e.getSha256Hash() != null && !e.getSha256Hash().isBlank() && e.getSizeBytes() > 0)
                .map(Evidence::getReportId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        long validEvidenceReports = reports.stream().filter(r -> reportIdsWithValidEvidence.contains(r.getId())).count();
        long missingOrUnusableEvidence = Math.max(0L, totalReports - validEvidenceReports);

        long validLocationReports = reports.stream().filter(r ->
                r.getLocation() != null
                        && (r.getLocation().getX() != 0.0 || r.getLocation().getY() != 0.0)
                        && r.getLocation().getY() >= -90 && r.getLocation().getY() <= 90
                        && r.getLocation().getX() >= -180 && r.getLocation().getX() <= 180).count();

        long acceptedDup = suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.ACCEPTED).count();
        long rejectedDup = suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.REJECTED).count();
        long reviewedDupTotal = acceptedDup + rejectedDup;

        long completedAnalyses = analyses.stream().filter(a -> a.getStatus() == AIAnalysisStatus.COMPLETED).count();
        long aiOverrides = reviews.stream()
                .filter(r -> "REVIEWER_OVERRIDE".equals(r.getActionType()) || "OVERRIDE_CLASSIFICATION".equals(r.getActionType()))
                .count();
        long incorrectCategoryFeedback = feedbacks.stream()
                .filter(f -> "INCORRECT_AI".equalsIgnoreCase(f.getFeedbackType()))
                .count();
        long incorrectLocationFlags = feedbacks.stream()
                .filter(f -> "INCORRECT_LOCATION".equalsIgnoreCase(f.getFeedbackType()))
                .count();
        long inappropriateFlags = feedbacks.stream()
                .filter(f -> "INAPPROPRIATE_CONTENT".equalsIgnoreCase(f.getFeedbackType()))
                .count();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cityId", effectiveCity != null ? effectiveCity : "ALL");
        out.put("totalReports", totalReports);
        out.put("totalIncidents", totalIncidents);
        out.put("incompleteSubmissions", incompleteReports);
        out.put("incompleteReportPercentage", totalReports > 0
                ? round1(incompleteReports * 100.0 / totalReports) : NOT_ENOUGH_DATA);
        out.put("missingOrUnusableEvidence", missingOrUnusableEvidence);
        out.put("incorrectCategorySuggestions", aiOverrides + incorrectCategoryFeedback);
        out.put("incorrectLocationFlags", incorrectLocationFlags);
        out.put("spamOrRejectedCount", rejectedCount);
        out.put("inappropriateContentFlags", inappropriateFlags);
        out.put("validReportPercentage", totalIncidents > 0
                ? round1((totalIncidents - rejectedCount) * 100.0 / totalIncidents) : NOT_ENOUGH_DATA);
        out.put("reviewerRejectionRate", totalIncidents > 0
                ? round1(rejectedCount * 100.0 / totalIncidents) : NOT_ENOUGH_DATA);
        out.put("duplicateSuggestionAccuracy", reviewedDupTotal > 0
                ? round1(acceptedDup * 100.0 / reviewedDupTotal) : NOT_ENOUGH_DATA);
        out.put("aiClassificationCorrectionRate", completedAnalyses > 0
                ? round1(aiOverrides * 100.0 / completedAnalyses) : NOT_ENOUGH_DATA);
        out.put("evidenceQualityPercentage", totalReports > 0
                ? round1(validEvidenceReports * 100.0 / totalReports) : NOT_ENOUGH_DATA);
        out.put("locationAccuracyPercentage", totalReports > 0
                ? round1(validLocationReports * 100.0 / totalReports) : NOT_ENOUGH_DATA);
        return out;
    }

    public Map<String, Object> getReviewerAnalytics(String cityId, UserPrincipal caller) {
        return getReviewerAnalytics(cityId, null, null, null, null, null, caller);
    }

    public Map<String, Object> getReviewerAnalytics(String cityId,
                                                    Instant fromDate,
                                                    Instant toDate,
                                                    IssueCategory categoryFilter,
                                                    String wardIdFilter,
                                                    IncidentStatus statusFilter,
                                                    UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        String cleanWard = wardIdFilter != null && !wardIdFilter.isBlank() ? wardIdFilter.trim() : null;

        List<Incident> incidents = (effectiveCity == null
                ? incidentRepository.findAll()
                : incidentRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity)).stream()
                .filter(i -> i.getMergedIntoIncidentId() == null || i.getMergedIntoIncidentId().isBlank())
                .filter(i -> inTimeWindow(i.getCreatedAt(), fromDate, toDate))
                .filter(i -> categoryFilter == null || i.getCategory() == categoryFilter)
                .filter(i -> cleanWard == null || cleanWard.equalsIgnoreCase(i.getWardId()))
                .filter(i -> statusFilter == null || i.getStatus() == statusFilter)
                .toList();

        Set<String> incidentIds = incidents.stream().map(Incident::getId).filter(Objects::nonNull).collect(Collectors.toSet());
        boolean scopedByDimension = categoryFilter != null || cleanWard != null || statusFilter != null;

        List<IncidentReview> reviews = (effectiveCity == null
                ? reviewRepository.findAll()
                : reviewRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity)).stream()
                .filter(r -> inTimeWindow(r.getCreatedAt(), fromDate, toDate))
                .filter(r -> !scopedByDimension || incidentIds.contains(r.getIncidentId()))
                .toList();
        List<Evidence> resolutionEvidence = (effectiveCity == null
                ? evidenceRepository.findAll()
                : evidenceRepository.findByCityId(effectiveCity)).stream()
                .filter(e -> "RESOLUTION_PROOF".equalsIgnoreCase(e.getEvidenceType()))
                .filter(e -> !scopedByDimension || incidentIds.contains(e.getIncidentId()))
                .toList();

        Map<String, List<Incident>> assignedByReviewer = incidents.stream()
                .filter(i -> i.getAssignedReviewerEmail() != null && !i.getAssignedReviewerEmail().isBlank())
                .collect(Collectors.groupingBy(Incident::getAssignedReviewerEmail));

        Map<String, List<IncidentReview>> reviewsByActor = reviews.stream()
                .filter(r -> r.getReviewerEmail() != null && !r.getReviewerEmail().isBlank())
                .collect(Collectors.groupingBy(IncidentReview::getReviewerEmail));

        Map<String, Instant> firstReviewTimeByIncident = new LinkedHashMap<>();
        for (IncidentReview rev : reviews) {
            if (rev.getIncidentId() != null && rev.getCreatedAt() != null) {
                firstReviewTimeByIncident.merge(rev.getIncidentId(), rev.getCreatedAt(),
                        (a, b) -> a.isBefore(b) ? a : b);
            }
        }

        Set<String> allReviewers = new HashSet<>(assignedByReviewer.keySet());
        allReviewers.addAll(reviewsByActor.keySet());

        Map<String, Incident> incidentMap = incidents.stream()
                .filter(i -> i.getId() != null)
                .collect(Collectors.toMap(Incident::getId, i -> i, (a, b) -> a));

        List<Map<String, Object>> reviewerStats = new ArrayList<>();
        for (String email : allReviewers.stream().sorted().toList()) {
            List<Incident> assigned = assignedByReviewer.getOrDefault(email, List.of());
            List<IncidentReview> actorReviews = reviewsByActor.getOrDefault(email, List.of());

            Set<String> reviewedIncidentIds = actorReviews.stream()
                    .map(IncidentReview::getIncidentId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());

            long pending = assigned.stream()
                    .filter(i -> i.getStatus() != IncidentStatus.RESOLVED && i.getStatus() != IncidentStatus.REJECTED)
                    .count();
            long completed = assigned.stream()
                    .filter(i -> i.getStatus() == IncidentStatus.RESOLVED || i.getStatus() == IncidentStatus.REJECTED)
                    .count();

            List<Double> hoursList = new ArrayList<>();
            for (String incId : reviewedIncidentIds) {
                Incident inc = incidentMap.get(incId);
                Instant firstRev = firstReviewTimeByIncident.get(incId);
                if (inc != null && inc.getCreatedAt() != null && firstRev != null && !firstRev.isBefore(inc.getCreatedAt())) {
                    hoursList.add(Duration.between(inc.getCreatedAt(), firstRev).toMinutes() / 60.0);
                }
            }
            Object avgHours = hoursList.isEmpty()
                    ? NOT_ENOUGH_DATA
                    : round1(hoursList.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));

            long corrections = actorReviews.stream().filter(r -> "REVIEWER_OVERRIDE".equals(r.getActionType())).count();

            User u = userRepository.findByEmail(email).orElse(null);
            long resEvidenceCount = u != null
                    ? resolutionEvidence.stream().filter(e -> u.getId().equals(e.getUploaderId())).count()
                    : 0L;

            long reopened = assigned.stream()
                    .filter(i -> i.getFusionHistory() != null
                            && i.getFusionHistory().stream().anyMatch(Incident.FusionRecord::isReversed))
                    .count();

            List<Double> completionHours = new ArrayList<>();
            for (Incident inc : assigned) {
                if ((inc.getStatus() == IncidentStatus.RESOLVED || inc.getStatus() == IncidentStatus.REJECTED)
                        && inc.getCreatedAt() != null
                        && inc.getUpdatedAt() != null
                        && !inc.getUpdatedAt().isBefore(inc.getCreatedAt())) {
                    completionHours.add(Duration.between(inc.getCreatedAt(), inc.getUpdatedAt()).toMinutes() / 60.0);
                }
            }
            Object avgCompletionHours = completionHours.isEmpty()
                    ? NOT_ENOUGH_DATA
                    : round1(completionHours.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("reviewerEmail", email);
            row.put("reportsAssigned", assigned.size());
            row.put("reportsReviewed", reviewedIncidentIds.size());
            row.put("pendingWorkload", pending);
            row.put("reviewCompletionRate", !assigned.isEmpty() ? round1(completed * 100.0 / assigned.size()) : NOT_ENOUGH_DATA);
            row.put("averageHoursToFirstReview", avgHours);
            row.put("averageCompletionHours", avgCompletionHours);
            row.put("reopenedIncidents", reopened);
            row.put("reviewerCorrections", corrections);
            row.put("reviewerCorrectionRate", !actorReviews.isEmpty() ? round1(corrections * 100.0 / actorReviews.size()) : NOT_ENOUGH_DATA);
            row.put("resolutionEvidenceSubmitted", resEvidenceCount);
            reviewerStats.add(row);
        }

        return Map.of(
                "cityId", effectiveCity != null ? effectiveCity : "ALL",
                "publicRankingDisabled", true,
                "fairnessNotice", "Operational metrics measure workload distribution and case complexity, not an automated ranking of individual reviewer performance.",
                "reviewers", reviewerStats
        );
    }

    public Map<String, Object> buildPilotEvaluationReport(String pilotId, UserPrincipal caller) {
        PilotCampaign campaign = pilotRepository.findById(pilotId)
                .orElseThrow(() -> new ResourceNotFoundException("Pilot campaign not found: " + pilotId));
        cityAccessValidator.assertCanAccessCity(caller, campaign.getCityId());

        String cityId = campaign.getCityId();
        List<Report> reports = reportRepository.findByCityIdOrderByCreatedAtDesc(cityId);
        List<Incident> incidents = incidentRepository.findByCityIdOrderByCreatedAtDesc(cityId);
        List<DuplicateSuggestion> suggestions = suggestionRepository.findByCityIdOrderByCreatedAtDesc(cityId);
        List<CommunityFeedback> feedbacks = feedbackRepository.findByCityIdOrderByCreatedAtDesc(cityId);
        List<Evidence> evidence = evidenceRepository.findByCityId(cityId);
        List<ImprovementTask> improvements = improvementRepository.findByCityIdOrderByCreatedAtDesc(cityId);

        long activeCitizens = reports.stream().map(Report::getReporterId).filter(Objects::nonNull).distinct().count();
        long confirmedIncidents = incidents.stream().filter(Incident::isVerified).count();
        long resolvedIncidents = incidents.stream().filter(i -> i.getStatus() == IncidentStatus.RESOLVED).count();
        long resEvidenceCount = evidence.stream().filter(e -> "RESOLUTION_PROOF".equalsIgnoreCase(e.getEvidenceType())).count();

        List<Integer> ratings = feedbacks.stream().map(CommunityFeedback::getRating).filter(Objects::nonNull).toList();
        Object avgSatisfaction = ratings.isEmpty()
                ? NOT_ENOUGH_DATA
                : round1(ratings.stream().mapToInt(Integer::intValue).average().orElse(0.0));

        Map<String, Object> quality = getReportQualityMetrics(cityId, caller);
        Map<String, Object> reviewerAnalytics = getReviewerAnalytics(cityId, caller);
        Map<String, Object> telemetry = monitoringService.getSnapshot();

        List<String> problems = improvements.stream()
                .filter(t -> "BUG".equalsIgnoreCase(t.getItemType()))
                .map(ImprovementTask::getTitle)
                .toList();
        List<String> recommendations = improvements.stream()
                .filter(t -> !"BUG".equalsIgnoreCase(t.getItemType()))
                .map(ImprovementTask::getTitle)
                .toList();

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("pilotId", campaign.getId());
        report.put("pilotName", campaign.getName());
        report.put("cityId", cityId);
        report.put("pilotDuration", Map.of(
                "startDate", campaign.getStartDate() != null ? campaign.getStartDate().toString() : NOT_ENOUGH_DATA,
                "endDate", campaign.getEndDate() != null ? campaign.getEndDate().toString() : NOT_ENOUGH_DATA
        ));
        report.put("participatingWardsCount", campaign.getParticipatingWardIds().size());
        report.put("participatingWardIds", campaign.getParticipatingWardIds());
        report.put("activeCitizensCount", activeCitizens);
        report.put("reportsSubmitted", reports.size());
        report.put("confirmedIncidents", confirmedIncidents);
        report.put("resolvedIncidents", resolvedIncidents);
        report.put("duplicateSuggestionOutcomes", Map.of(
                "total", suggestions.size(),
                "accepted", suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.ACCEPTED).count(),
                "rejected", suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.REJECTED).count(),
                "reversed", suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.REVERSED).count(),
                "pending", suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.PENDING).count()
        ));
        report.put("aiCorrectionRate", quality.get("aiClassificationCorrectionRate"));
        report.put("reviewerWorkload", reviewerAnalytics.get("reviewers"));
        report.put("resolutionEvidenceRate", resolvedIncidents > 0
                ? round1(Math.min(100.0, resEvidenceCount * 100.0 / resolvedIncidents)) : NOT_ENOUGH_DATA);
        report.put("citizenSatisfactionAverageOutOf5", avgSatisfaction);
        report.put("technicalReliability", Map.of(
                "uptimeMs", telemetry.get("uptimeMs"),
                "databaseStatus", telemetry.get("databaseStatus"),
                "metrics", telemetry.get("metrics"),
                "alerts", telemetry.get("alerts")
        ));
        report.put("identifiedProblems", problems.isEmpty() ? List.of(NOT_ENOUGH_DATA) : problems);
        report.put("recommendedImprovements", recommendations.isEmpty() ? List.of(NOT_ENOUGH_DATA) : recommendations);
        report.put("generatedAt", Instant.now().toString());
        return report;
    }

    public List<CommunityFeedback> listCityFeedback(String cityId, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        return effectiveCity == null
                ? feedbackRepository.findAll()
                : feedbackRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
    }

    public CommunityFeedback respondToFeedback(String feedbackId, String adminStatus, String adminResponse, UserPrincipal actor) {
        CommunityFeedback fb = feedbackRepository.findById(feedbackId)
                .orElseThrow(() -> new ResourceNotFoundException("Feedback not found: " + feedbackId));
        if (fb.getCityId() != null) {
            cityAccessValidator.assertCanAccessCity(actor, fb.getCityId());
        }
        String normalized = adminStatus != null ? adminStatus.trim().toUpperCase() : "REVIEWED";
        if (!Set.of("OPEN", "REVIEWED", "ACTIONED", "DISMISSED").contains(normalized)) {
            throw new IllegalArgumentException("adminStatus must be OPEN, REVIEWED, ACTIONED, or DISMISSED.");
        }
        fb.setAdminStatus(normalized);
        fb.setAdminResponse(adminResponse != null ? adminResponse.trim() : "");
        fb.setReviewedBy(actor.getEmail());
        fb.setReviewedAt(Instant.now());
        CommunityFeedback saved = feedbackRepository.save(fb);
        auditLogService.record(fb.getCityId(), actor, "FEEDBACK_REVIEWED",
                "CommunityFeedback", saved.getId(), Map.of("status", normalized));
        return saved;
    }

    public List<ImprovementTask> listImprovements(String cityId, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        return effectiveCity == null
                ? improvementRepository.findAll()
                : improvementRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
    }

    public ImprovementTask createImprovement(String cityId,
                                               String sourceFeedbackId,
                                               String title,
                                               String description,
                                               String itemType,
                                               String priority,
                                               String assignedOwner,
                                               UserPrincipal actor) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(actor, cityId);
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Improvement title is required.");
        }
        ImprovementTask task = new ImprovementTask();
        task.setCityId(effectiveCity != null ? effectiveCity : "hyd-in");
        task.setSourceFeedbackId(sourceFeedbackId);
        task.setTitle(title.trim());
        task.setDescription(description != null ? description.trim() : "");
        task.setItemType(itemType != null ? itemType.trim().toUpperCase() : "IMPROVEMENT");
        task.setPriority(priority != null ? priority.trim().toUpperCase() : "MEDIUM");
        task.setStatus("OPEN");
        task.setAssignedOwner(assignedOwner);
        task.getChangeHistory().add(Map.of(
                "actor", actor.getEmail(),
                "action", "CREATED",
                "status", "OPEN",
                "timestamp", Instant.now().toString()
        ));
        ImprovementTask saved = improvementRepository.save(task);
        auditLogService.record(saved.getCityId(), actor, "IMPROVEMENT_CREATED",
                "ImprovementTask", saved.getId(), Map.of("type", saved.getItemType(), "priority", saved.getPriority()));
        return saved;
    }

    public ImprovementTask updateImprovement(String id,
                                               String status,
                                               String priority,
                                               String assignedOwner,
                                               String note,
                                               UserPrincipal actor) {
        ImprovementTask task = improvementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Improvement task not found: " + id));
        cityAccessValidator.assertCanAccessCity(actor, task.getCityId());

        if (status != null && !status.isBlank()) task.setStatus(status.trim().toUpperCase());
        if (priority != null && !priority.isBlank()) task.setPriority(priority.trim().toUpperCase());
        if (assignedOwner != null) task.setAssignedOwner(assignedOwner.trim());
        task.getChangeHistory().add(Map.of(
                "actor", actor.getEmail(),
                "action", "UPDATED",
                "status", task.getStatus(),
                "note", note != null ? note.trim() : "",
                "timestamp", Instant.now().toString()
        ));
        ImprovementTask saved = improvementRepository.save(task);
        auditLogService.record(saved.getCityId(), actor, "IMPROVEMENT_UPDATED",
                "ImprovementTask", saved.getId(), Map.of("status", saved.getStatus()));
        return saved;
    }

    public Map<String, Object> anonymizeAndDeleteAccount(UserPrincipal actor) {
        User user = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        String originalCity = user.getCityId();
        user.setFullName("Deleted User");
        user.setPhone(null);
        user.setEmail("deleted-" + user.getId() + "@anonymized.local");
        user.setActive(false);
        userRepository.save(user);

        List<Report> userReports = reportRepository.findByReporterIdOrderByCreatedAtDesc(user.getId());
        for (Report r : userReports) {
            r.setReporterEmail(null);
            reportRepository.save(r);
        }

        List<PrivacyRequest> requests = privacyRequestRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        for (PrivacyRequest req : requests) {
            if ("DELETION".equalsIgnoreCase(req.getRequestType())) {
                req.setStatus("COMPLETED");
                privacyRequestRepository.save(req);
            }
        }

        auditLogService.record(originalCity, actor, "ACCOUNT_ANONYMIZED_DELETED",
                "User", user.getId(), Map.of("scrubbedReports", userReports.size()));

        return Map.of(
                "deleted", true,
                "anonymizedUserId", user.getId(),
                "scrubbedReportsCount", userReports.size()
        );
    }

    public Map<String, Object> exportAnonymizedCityData(String cityId, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        List<Incident> incidents = effectiveCity == null
                ? incidentRepository.findAll()
                : incidentRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
        List<Report> reports = effectiveCity == null
                ? reportRepository.findAll()
                : reportRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);

        List<Map<String, Object>> safeReports = reports.stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("referenceCode", r.getReferenceCode());
            m.put("cityId", r.getCityId());
            m.put("category", r.getCategory());
            m.put("status", r.getStatus());
            m.put("incidentId", r.getIncidentId());
            m.put("createdAt", r.getCreatedAt());
            return m;
        }).toList();

        List<Map<String, Object>> safeIncidents = incidents.stream().map(i -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", i.getId());
            m.put("incidentCode", i.getIncidentCode());
            m.put("cityId", i.getCityId());
            m.put("wardId", i.getWardId());
            m.put("category", i.getCategory());
            m.put("status", i.getStatus());
            m.put("priority", i.getPriority());
            m.put("priorityScore", i.getPriorityScore());
            m.put("verified", i.isVerified());
            m.put("reportCount", i.getReportCount());
            m.put("createdAt", i.getCreatedAt());
            return m;
        }).toList();

        auditLogService.record(effectiveCity, caller, "PILOT_DATA_EXPORTED",
                "City", effectiveCity != null ? effectiveCity : "ALL",
                Map.of("incidentCount", safeIncidents.size(), "reportCount", safeReports.size()));

        return Map.of(
                "cityId", effectiveCity != null ? effectiveCity : "ALL",
                "exportedAt", Instant.now().toString(),
                "piiStripped", true,
                "incidents", safeIncidents,
                "reports", safeReports
        );
    }

    public AuditLog recordBackupVerification(String cityId, String provider, String snapshotReference, UserPrincipal actor) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(actor, cityId);
        return auditLogService.record(effectiveCity, actor, "BACKUP_VERIFIED",
                "DatabaseBackup", snapshotReference != null ? snapshotReference.trim() : "supabase-snapshot",
                Map.of("provider", provider != null ? provider.trim() : "Supabase PostgreSQL", "verifiedAt", Instant.now().toString()));
    }

    private boolean isDeletedOrInvalid(Report r) {
        if (r == null || r.getId() == null) return true;
        String status = r.getStatus() != null ? r.getStatus().trim().toUpperCase() : "";
        return "DELETED".equals(status) || "ANONYMIZED".equals(status) || "INVALID".equals(status);
    }

    private boolean inTimeWindow(Instant ts, Instant from, Instant to) {
        if (ts == null) return from == null && to == null;
        if (from != null && ts.isBefore(from)) return false;
        return to == null || !ts.isAfter(to);
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
