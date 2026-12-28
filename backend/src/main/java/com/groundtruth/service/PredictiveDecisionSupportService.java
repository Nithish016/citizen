package com.groundtruth.service;

import com.groundtruth.config.AppProperties;
import com.groundtruth.config.CityBootstrapRunner;
import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.City;
import com.groundtruth.model.DuplicateDecisionStatus;
import com.groundtruth.model.DuplicateSuggestion;
import com.groundtruth.model.Evidence;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.Role;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.CityRepository;
import com.groundtruth.repository.DuplicateSuggestionRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
public class PredictiveDecisionSupportService {

    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ISO_LOCAL_DATE.withZone(ZoneOffset.UTC);
    private static final List<String> SAFE_ROLLBACK_MODELS = List.of("gemini-2.5-flash", "gpt-4o-mini", "placeholder");

    private final IncidentRepository incidentRepository;
    private final ReportRepository reportRepository;
    private final EvidenceRepository evidenceRepository;
    private final AIAnalysisRepository aiAnalysisRepository;
    private final DuplicateSuggestionRepository suggestionRepository;
    private final CityRepository cityRepository;
    private final CityAccessValidator cityAccessValidator;
    private final AuditLogService auditLogService;
    private final AppProperties appProperties;

    public PredictiveDecisionSupportService(IncidentRepository incidentRepository,
                                            ReportRepository reportRepository,
                                            EvidenceRepository evidenceRepository,
                                            AIAnalysisRepository aiAnalysisRepository,
                                            DuplicateSuggestionRepository suggestionRepository,
                                            CityRepository cityRepository,
                                            CityAccessValidator cityAccessValidator,
                                            AuditLogService auditLogService,
                                            AppProperties appProperties) {
        this.incidentRepository = incidentRepository;
        this.reportRepository = reportRepository;
        this.evidenceRepository = evidenceRepository;
        this.aiAnalysisRepository = aiAnalysisRepository;
        this.suggestionRepository = suggestionRepository;
        this.cityRepository = cityRepository;
        this.cityAccessValidator = cityAccessValidator;
        this.auditLogService = auditLogService;
        this.appProperties = appProperties;
    }

    public Map<String, Object> getDecisionSupport(String incidentId, UserPrincipal caller) {
        Incident inc = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + incidentId));
        cityAccessValidator.assertCanAccessCity(caller, inc.getCityId());

        List<Evidence> evidence = evidenceRepository.findByIncidentIdOrderByUploadedAtDesc(incidentId);
        List<AIAnalysis> analyses = aiAnalysisRepository.findByIncidentIdOrderByCreatedAtDesc(incidentId);
        AIAnalysis latestAi = analyses.isEmpty() ? null : analyses.get(0);
        List<DuplicateSuggestion> pendingDups = suggestionRepository
                .findByTargetIncidentIdAndStatusOrderBySimilarityScoreDesc(incidentId, DuplicateDecisionStatus.PENDING);

        long nearbyHistoricalCount = 0;
        if (inc.getLocation() != null && inc.getCityId() != null) {
            List<Incident> nearby = incidentRepository.findNearby(
                    inc.getCityId(),
                    inc.getLocation().getY(),
                    inc.getLocation().getX(),
                    500.0);
            nearbyHistoricalCount = nearby.stream()
                    .filter(other -> !incidentId.equals(other.getId()))
                    .filter(other -> other.getMergedIntoIncidentId() == null)
                    .count();
        }

        long sameCategoryOpenCount = inc.getCityId() != null && inc.getCategory() != null
                ? incidentRepository.findByCityIdOrderByCreatedAtDesc(inc.getCityId()).stream()
                        .filter(o -> o.getMergedIntoIncidentId() == null)
                        .filter(o -> o.getCategory() == inc.getCategory())
                        .filter(o -> o.getStatus() != IncidentStatus.RESOLVED && o.getStatus() != IncidentStatus.REJECTED)
                        .count()
                : 0L;

        boolean hasCitizenPhoto = evidence.stream().anyMatch(e -> "CITIZEN_PHOTO".equalsIgnoreCase(e.getEvidenceType()));
        boolean hasResolutionProof = evidence.stream().anyMatch(e -> "RESOLUTION_PROOF".equalsIgnoreCase(e.getEvidenceType()));

        List<Map<String, Object>> suggestedNextActions = new ArrayList<>();
        if (!inc.isVerified()) {
            suggestedNextActions.add(Map.of(
                    "action", "Inspect uploaded photo evidence and verify location before status escalation.",
                    "supportingEvidence", "Evidence count=" + evidence.size() + ", verified=" + inc.isVerified(),
                    "uncertainty", latestAi != null && latestAi.getUncertainties() != null && !latestAi.getUncertainties().isEmpty()
                            ? String.join("; ", latestAi.getUncertainties())
                            : "Human visual confirmation required."
            ));
        }
        if (!pendingDups.isEmpty()) {
            suggestedNextActions.add(Map.of(
                    "action", "Review " + pendingDups.size() + " pending duplicate cluster candidate(s) for Evidence Fusion.",
                    "supportingEvidence", pendingDups.size() + " geo/category/text suggestion(s) pending human review",
                    "uncertainty", "Nearby reports require photo/description comparison before merging."
            ));
        }
        if (nearbyHistoricalCount >= 2) {
            suggestedNextActions.add(Map.of(
                    "action", "Prioritize recurrence inspection (potential pattern near location).",
                    "supportingEvidence", nearbyHistoricalCount + " other incident(s) recorded within 500m in " + inc.getCityId(),
                    "uncertainty", "Proximity alone does not confirm a common infrastructure root cause."
            ));
        }
        if (inc.getStatus() == IncidentStatus.RESOLVED && !hasResolutionProof) {
            suggestedNextActions.add(Map.of(
                    "action", "Attach documented resolution proof photo before closing public impact records.",
                    "supportingEvidence", "Status is RESOLVED with 0 RESOLUTION_PROOF attachments",
                    "uncertainty", "Resolution cannot be audited as evidence-backed without proof media."
            ));
        }
        if (suggestedNextActions.isEmpty()) {
            suggestedNextActions.add(Map.of(
                    "action", "Monitor ongoing review lifecycle; no anomalous blockers detected.",
                    "supportingEvidence", "Status=" + inc.getStatus() + ", evidence=" + evidence.size(),
                    "uncertainty", "Advisory check reflects currently stored database records only."
            ));
        }

        String suggestedInvestigationPriority = (nearbyHistoricalCount >= 2 || "HIGH".equalsIgnoreCase(inc.getPriority()) || "CRITICAL".equalsIgnoreCase(inc.getPriority()))
                ? "ELEVATED_REVIEW_RECOMMENDED"
                : "STANDARD_REVIEW";

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("incidentId", inc.getId());
        out.put("incidentCode", inc.getIncidentCode());
        out.put("cityId", inc.getCityId());
        out.put("humanAuthorityRequired", true);
        out.put("advisoryDisclaimer",
                "AI decision support summarizes stored evidence and spatial context only. Human reviewers retain sole verification and merge authority.");
        out.put("emergingIssueSummary", nearbyHistoricalCount >= 2
                ? "Potential recurring pattern: " + nearbyHistoricalCount + " nearby incidents within 500m."
                : "No spatial spike detected within 500m baseline.");
        out.put("evidenceSummary", Map.of(
                "totalEvidenceCount", evidence.size(),
                "hasCitizenPhoto", hasCitizenPhoto,
                "hasResolutionProof", hasResolutionProof,
                "aiVisibleEvidence", latestAi != null && latestAi.getVisibleEvidence() != null ? latestAi.getVisibleEvidence() : List.of(),
                "aiUncertainties", latestAi != null && latestAi.getUncertainties() != null ? latestAi.getUncertainties() : List.of()
        ));
        out.put("potentialDuplicateClusterCount", pendingDups.size());
        out.put("historicalIssueContext", Map.of(
                "nearbyIncidents500m", nearbyHistoricalCount,
                "sameCategoryOpenInCity", sameCategoryOpenCount
        ));
        out.put("suggestedInvestigationPriority", suggestedInvestigationPriority);
        out.put("suggestedNextActions", suggestedNextActions);
        return out;
    }

    public Map<String, Object> getEvidenceBackedResolutionTrends(String cityId, Instant fromDate, Instant toDate, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        List<Incident> incidents = (effectiveCity == null
                ? incidentRepository.findAll()
                : incidentRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity)).stream()
                .filter(i -> i.getMergedIntoIncidentId() == null)
                .filter(i -> fromDate == null || (i.getCreatedAt() != null && !i.getCreatedAt().isBefore(fromDate)))
                .filter(i -> toDate == null || (i.getCreatedAt() != null && !i.getCreatedAt().isAfter(toDate)))
                .toList();

        List<Evidence> evidenceList = effectiveCity == null
                ? evidenceRepository.findAll()
                : evidenceRepository.findByCityId(effectiveCity);
        Set<String> incIdsWithProof = evidenceList.stream()
                .filter(e -> "RESOLUTION_PROOF".equalsIgnoreCase(e.getEvidenceType()) && e.getIncidentId() != null)
                .map(Evidence::getIncidentId)
                .collect(Collectors.toSet());

        Map<String, Long> dailyBacked = new TreeMap<>();
        long backedCount = 0;
        long resolvedTotal = 0;
        for (Incident inc : incidents) {
            if (inc.getStatus() == IncidentStatus.RESOLVED) {
                resolvedTotal++;
                if (incIdsWithProof.contains(inc.getId())) {
                    backedCount++;
                    Instant ts = inc.getUpdatedAt() != null ? inc.getUpdatedAt() : inc.getCreatedAt();
                    if (ts != null) {
                        dailyBacked.merge(DAY_FMT.format(ts), 1L, Long::sum);
                    }
                }
            }
        }
        List<Map<String, Object>> series = dailyBacked.entrySet().stream()
                .map(e -> Map.<String, Object>of("label", e.getKey(), "count", e.getValue()))
                .toList();

        return Map.of(
                "totalResolved", resolvedTotal,
                "evidenceBackedResolved", backedCount,
                "resolvedWithoutProof", Math.max(0L, resolvedTotal - backedCount),
                "series", series
        );
    }

    public Map<String, Object> getModelVersionStatus() {
        return Map.of(
                "provider", appProperties.getAi().getProvider(),
                "activeModelVersion", appProperties.getAi().getModel(),
                "providerConfigured", appProperties.getAi().isConfigured(),
                "availableRollbackModels", SAFE_ROLLBACK_MODELS,
                "secretsExposedInFrontend", false
        );
    }

    public Map<String, Object> updateOrRollbackModelVersion(String modelVersion, String reason, UserPrincipal actor) {
        String clean = modelVersion != null ? modelVersion.trim() : "";
        if (!SAFE_ROLLBACK_MODELS.contains(clean)) {
            throw new IllegalArgumentException("Unsupported model version for rollback/selection: " + clean);
        }
        String previous = appProperties.getAi().getModel();
        appProperties.getAi().setModel(clean);
        if ("placeholder".equalsIgnoreCase(clean)) {
            appProperties.getAi().setProvider("placeholder");
        }
        String auditCity = actor != null && actor.getCityId() != null
                ? actor.getCityId()
                : appProperties.getCity().getDefaultId();
        auditLogService.record(auditCity, actor, "AI_MODEL_VERSION_CHANGED",
                "AIConfig", clean,
                Map.of("previousModel", previous, "newModel", clean, "reason", reason != null ? reason : "Operator update"));
        return Map.of(
                "previousModelVersion", previous,
                "activeModelVersion", appProperties.getAi().getModel(),
                "provider", appProperties.getAi().getProvider()
        );
    }

    public Map<String, Object> getCrossCityAggregatedTrends(UserPrincipal caller) {
        boolean isPlatformAdmin = caller != null && caller.getRole() == Role.PLATFORM_ADMIN;
        List<City> cities = cityRepository.findAll();
        if (cities.isEmpty()) {
            cities = CityBootstrapRunner.buildDefaultIndianCities();
        }
        List<City> scoped = cities.stream()
                .filter(c -> isPlatformAdmin || (caller != null && c.getCityId().equals(caller.getCityId())))
                .toList();

        List<Map<String, Object>> comparisons = new ArrayList<>();
        for (City city : scoped) {
            String cid = city.getCityId();
            long reports = reportRepository.countByCityId(cid);
            List<Incident> incs = incidentRepository.findByCityIdOrderByCreatedAtDesc(cid).stream()
                    .filter(i -> i.getMergedIntoIncidentId() == null)
                    .toList();
            long unresolved = incs.stream()
                    .filter(i -> i.getStatus() != IncidentStatus.RESOLVED && i.getStatus() != IncidentStatus.REJECTED)
                    .count();
            long verified = incs.stream().filter(Incident::isVerified).count();
            boolean forecastEligible = reports >= 10 && spanDays(incs) >= 14;

            comparisons.add(Map.of(
                    "cityId", cid,
                    "cityName", city.getName(),
                    "reportCount", reports,
                    "canonicalIncidents", incs.size(),
                    "unresolvedIncidents", unresolved,
                    "verifiedIncidents", verified,
                    "forecastStatus", forecastEligible ? "ELIGIBLE" : "Insufficient data for reliable prediction."
            ));
        }

        return Map.of(
                "scope", isPlatformAdmin ? "GLOBAL_AGGREGATED" : "CITY_SCOPED:" + (caller != null ? caller.getCityId() : ""),
                "cities", comparisons,
                "note", "Each city is evaluated strictly on its own dataset; sparse cities never inherit forecasts from other cities."
        );
    }

    private long spanDays(List<Incident> incs) {
        List<Instant> ts = incs.stream().map(Incident::getCreatedAt).filter(Objects::nonNull).sorted().toList();
        if (ts.size() < 2) return 0L;
        return ChronoUnit.DAYS.between(ts.get(0), ts.get(ts.size() - 1));
    }
}
