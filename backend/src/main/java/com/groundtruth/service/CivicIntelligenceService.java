package com.groundtruth.service;

import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.AIAnalysisStatus;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.DuplicateDecisionStatus;
import com.groundtruth.model.DuplicateSuggestion;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentReview;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Report;
import com.groundtruth.model.Ward;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.DuplicateSuggestionRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentReviewRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.repository.WardRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class CivicIntelligenceService {

    public static final String INSUFFICIENT_DATA = "INSUFFICIENT DATA";
    public static final String INSUFFICIENT_PREDICTION_MESSAGE = "Insufficient data for reliable prediction.";
    private static final int MIN_RECORDS_FOR_PREDICTION = 10;
    private static final int MIN_DAYS_SPAN_FOR_PREDICTION = 14;
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ISO_LOCAL_DATE.withZone(ZoneOffset.UTC);

    private final IncidentRepository incidentRepository;
    private final ReportRepository reportRepository;
    private final AIAnalysisRepository aiAnalysisRepository;
    private final IncidentReviewRepository reviewRepository;
    private final DuplicateSuggestionRepository suggestionRepository;
    private final WardRepository wardRepository;
    private final CityAccessValidator cityAccessValidator;
    private final PilotOperationsService pilotOperationsService;

    public CivicIntelligenceService(IncidentRepository incidentRepository,
                                    ReportRepository reportRepository,
                                    AIAnalysisRepository aiAnalysisRepository,
                                    IncidentReviewRepository reviewRepository,
                                    DuplicateSuggestionRepository suggestionRepository,
                                    WardRepository wardRepository,
                                    CityAccessValidator cityAccessValidator,
                                    PilotOperationsService pilotOperationsService) {
        this.incidentRepository = incidentRepository;
        this.reportRepository = reportRepository;
        this.aiAnalysisRepository = aiAnalysisRepository;
        this.reviewRepository = reviewRepository;
        this.suggestionRepository = suggestionRepository;
        this.wardRepository = wardRepository;
        this.cityAccessValidator = cityAccessValidator;
        this.pilotOperationsService = pilotOperationsService;
    }

    public Map<String, Object> getIntelligenceOverview(String cityId, Instant fromDate, Instant toDate, UserPrincipal caller) {
        return getIntelligenceOverview(cityId, fromDate, toDate, null, null, null, caller);
    }

    public Map<String, Object> getIntelligenceOverview(String cityId,
                                                     Instant fromDate,
                                                     Instant toDate,
                                                     IssueCategory categoryFilter,
                                                     String wardIdFilter,
                                                     IncidentStatus statusFilter,
                                                     UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        String cleanWard = wardIdFilter != null && !wardIdFilter.isBlank() ? wardIdFilter.trim() : null;
        List<Incident> allIncidents = loadIncidents(effectiveCity).stream()
                .filter(i -> i.getMergedIntoIncidentId() == null)
                .toList();

        List<Incident> filtered = filterByDate(allIncidents, fromDate, toDate).stream()
                .filter(i -> categoryFilter == null || i.getCategory() == categoryFilter)
                .filter(i -> cleanWard == null || cleanWard.equalsIgnoreCase(i.getWardId()))
                .filter(i -> statusFilter == null || i.getStatus() == statusFilter)
                .toList();
        Instant now = Instant.now();
        Instant sevenDaysAgo = now.minus(7, ChronoUnit.DAYS);
        Instant fourteenDaysAgo = now.minus(14, ChronoUnit.DAYS);

        // Emerging issue detection (last 7 days vs prior 7 days baseline, labeled strictly as potential patterns)
        Map<String, Long> recent7 = filtered.stream()
                .filter(i -> i.getCreatedAt() != null && !i.getCreatedAt().isBefore(sevenDaysAgo) && i.getCategory() != null)
                .collect(Collectors.groupingBy(i -> i.getCategory().name(), Collectors.counting()));
        Map<String, Long> prev7 = allIncidents.stream()
                .filter(i -> i.getCreatedAt() != null
                        && !i.getCreatedAt().isBefore(fourteenDaysAgo)
                        && i.getCreatedAt().isBefore(sevenDaysAgo)
                        && i.getCategory() != null)
                .collect(Collectors.groupingBy(i -> i.getCategory().name(), Collectors.counting()));

        List<Map<String, Object>> emergingSignals = new ArrayList<>();
        for (Map.Entry<String, Long> entry : recent7.entrySet()) {
            long current = entry.getValue();
            long baseline = prev7.getOrDefault(entry.getKey(), 0L);
            if (current >= 2 && (baseline == 0 || current >= baseline * 1.5)) {
                double growthPct = baseline > 0 ? Math.round(((current - baseline) * 1000.0 / baseline)) / 10.0 : 100.0;
                emergingSignals.add(Map.of(
                        "category", entry.getKey(),
                        "recentCount", current,
                        "baselineCount", baseline,
                        "growthPercent", growthPct,
                        "signal", "EMERGING_SPIKE",
                        "patternLabel", "POTENTIAL_PATTERN_NOT_CONFIRMED_EMERGENCY",
                        "uncertaintyNote", "Reflects statistical report delta only; requires human inspection."
                ));
            }
        }

        // Daily time-series trends: total, unresolved, and verified
        Map<String, Long> dailyCounts = new TreeMap<>();
        Map<String, Long> dailyUnresolved = new TreeMap<>();
        Map<String, Long> dailyVerified = new TreeMap<>();
        for (Incident inc : filtered) {
            if (inc.getCreatedAt() != null) {
                String day = DAY_FMT.format(inc.getCreatedAt());
                dailyCounts.merge(day, 1L, Long::sum);
                if (inc.getStatus() != IncidentStatus.RESOLVED && inc.getStatus() != IncidentStatus.REJECTED) {
                    dailyUnresolved.merge(day, 1L, Long::sum);
                }
                if (inc.isVerified()) {
                    dailyVerified.merge(day, 1L, Long::sum);
                }
            }
        }
        List<Map<String, Object>> timeSeries = dailyCounts.entrySet().stream()
                .map(e -> Map.<String, Object>of("label", e.getKey(), "count", e.getValue()))
                .toList();
        List<Map<String, Object>> unresolvedSeries = dailyUnresolved.entrySet().stream()
                .map(e -> Map.<String, Object>of("label", e.getKey(), "count", e.getValue()))
                .toList();
        List<Map<String, Object>> verificationSeries = dailyVerified.entrySet().stream()
                .map(e -> Map.<String, Object>of("label", e.getKey(), "count", e.getValue()))
                .toList();

        List<Map<String, Object>> categoryDistribution = filtered.stream()
                .filter(i -> i.getCategory() != null)
                .collect(Collectors.groupingBy(i -> i.getCategory().name(), Collectors.counting()))
                .entrySet().stream()
                .map(e -> Map.<String, Object>of("label", e.getKey(), "count", e.getValue()))
                .toList();

        // Spatial recurring incidents (~450m grid cells with >=2 incidents)
        List<Map<String, Object>> recurringZones = buildHotspotCells(filtered, false).stream()
                .filter(cell -> ((Number) cell.get("densityCount")).intValue() >= 2)
                .limit(10)
                .toList();

        // Ward distribution strictly matched against verified configured wards
        List<Ward> verifiedWards = effectiveCity != null ? wardRepository.findByCityId(effectiveCity) : List.of();
        Set<String> validWardKeys = verifiedWards.stream()
                .flatMap(w -> Stream.of(w.getId(), w.getCode()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<String, Long> wardDistribution = filtered.stream()
                .filter(i -> i.getWardId() != null && validWardKeys.contains(i.getWardId()))
                .collect(Collectors.groupingBy(Incident::getWardId, Collectors.counting()));

        long current7Total = recent7.values().stream().mapToLong(Long::longValue).sum();
        long prev7Total = prev7.values().stream().mapToLong(Long::longValue).sum();
        long unresolvedTotal = filtered.stream()
                .filter(i -> i.getStatus() != IncidentStatus.RESOLVED && i.getStatus() != IncidentStatus.REJECTED)
                .count();
        long verifiedTotal = filtered.stream().filter(Incident::isVerified).count();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cityId", effectiveCity != null ? effectiveCity : "ALL");
        out.put("totalIncidents", filtered.size());
        out.put("unresolvedIncidentsCount", unresolvedTotal);
        out.put("verifiedIncidentsCount", verifiedTotal);
        out.put("recurringZonesCount", recurringZones.size());
        out.put("recurringZones", recurringZones);
        out.put("emergingSignals", emergingSignals);
        out.put("historicalComparison", Map.of(
                "recent7DaysCount", current7Total,
                "previous7DaysCount", prev7Total,
                "deltaCount", current7Total - prev7Total
        ));
        out.put("timeSeries", timeSeries);
        out.put("unresolvedTrends", unresolvedSeries);
        out.put("verificationTrends", verificationSeries);
        out.put("byCategory", categoryDistribution);
        out.put("verifiedWardsConfigured", verifiedWards.size());
        out.put("wardDistribution", wardDistribution.entrySet().stream()
                .map(e -> Map.<String, Object>of("label", e.getKey(), "count", e.getValue()))
                .toList());
        return out;
    }

    public Map<String, Object> getHotspots(String cityId,
                                           String category,
                                           String severity,
                                           Instant fromDate,
                                           Instant toDate,
                                           boolean publicSafeOnly,
                                           UserPrincipal caller) {
        String effectiveCity = publicSafeOnly
                ? ((cityId != null && !cityId.isBlank()) ? cityId.trim() : "hyd-in")
                : cityAccessValidator.resolveEffectiveCityId(caller, cityId);

        List<Incident> filtered = filterByDate(loadIncidents(effectiveCity), fromDate, toDate).stream()
                .filter(i -> i.getMergedIntoIncidentId() == null)
                .filter(i -> category == null || category.isBlank()
                        || (i.getCategory() != null && category.equalsIgnoreCase(i.getCategory().name())))
                .filter(i -> severity == null || severity.isBlank()
                        || severity.equalsIgnoreCase(i.getPriority()))
                .toList();

        List<Map<String, Object>> cells = buildHotspotCells(filtered, publicSafeOnly);
        Map<String, Long> wardCounts = filtered.stream()
                .filter(i -> i.getWardId() != null && !i.getWardId().isBlank())
                .collect(Collectors.groupingBy(Incident::getWardId, Collectors.counting()));
        List<Ward> wards = effectiveCity != null ? wardRepository.findByCityId(effectiveCity) : List.of();

        return Map.of(
                "cityId", effectiveCity != null ? effectiveCity : "ALL",
                "publicSafeRounded", true,
                "matchedIncidentsCount", filtered.size(),
                "heatmapCells", cells,
                "wardDistribution", wardCounts,
                "verifiedWardsCount", wards.size()
        );
    }

    public Map<String, Object> getPredictiveAnalytics(String cityId, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        List<Report> reports = effectiveCity == null
                ? reportRepository.findAll()
                : reportRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
        List<Incident> incidents = loadIncidents(effectiveCity).stream()
                .filter(i -> i.getMergedIntoIncidentId() == null)
                .toList();

        List<Instant> timestamps = reports.stream()
                .map(Report::getCreatedAt)
                .filter(Objects::nonNull)
                .sorted()
                .toList();

        long spanDays = timestamps.size() >= 2
                ? ChronoUnit.DAYS.between(timestamps.get(0), timestamps.get(timestamps.size() - 1))
                : 0L;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cityId", effectiveCity != null ? effectiveCity : "ALL");
        out.put("sampleReportCount", reports.size());
        out.put("historicalSpanDays", spanDays);
        out.put("experimentalFeature", true);
        out.put("causalDisclaimer",
                "Forecasts reflect statistical baselines on historical reports only and do not imply causal municipal outcomes.");
        out.put("limitations", List.of(
                "Projections rely solely on historical platform report timestamps and spatial clusters.",
                "External events (monsoons, roadworks, holidays, municipal interventions) are not modeled.",
                "Insufficient data for reliable prediction is returned whenever fewer than 10 reports or fewer than 14 days of history exist."
        ));

        if (reports.size() < MIN_RECORDS_FOR_PREDICTION || spanDays < MIN_DAYS_SPAN_FOR_PREDICTION) {
            out.put("predictionStatus", INSUFFICIENT_DATA);
            out.put("message", INSUFFICIENT_PREDICTION_MESSAGE);
            out.put("expectedNext7DaysVolume", INSUFFICIENT_DATA);
            out.put("predictionInterval", INSUFFICIENT_DATA);
            out.put("recurrenceRiskEstimate", INSUFFICIENT_DATA);
            out.put("seasonalPattern", INSUFFICIENT_DATA);
            out.put("emergingCategoryForecast", INSUFFICIENT_DATA);
            out.put("unresolvedTrendForecast", INSUFFICIENT_DATA);
            out.put("areasNeedingHumanReview", List.of());
            out.put("categoryForecasts", List.of());
            out.put("holdoutValidation", Map.of("status", INSUFFICIENT_DATA));
            out.put("confidence", INSUFFICIENT_DATA);
            return out;
        }

        // Statistical weighted moving-average baseline with time-based walk-forward holdout validation
        Instant now = Instant.now();
        Instant sevenDaysAgo = now.minus(7, ChronoUnit.DAYS);
        Instant fourteenDaysAgo = now.minus(14, ChronoUnit.DAYS);
        Instant twentyOneDaysAgo = now.minus(21, ChronoUnit.DAYS);
        long last7 = timestamps.stream().filter(t -> !t.isBefore(sevenDaysAgo)).count();
        long prev7 = timestamps.stream().filter(t -> !t.isBefore(fourteenDaysAgo) && t.isBefore(sevenDaysAgo)).count();
        long prior7 = timestamps.stream().filter(t -> !t.isBefore(twentyOneDaysAgo) && t.isBefore(fourteenDaysAgo)).count();

        double expected7d = Math.round(((last7 * 0.65) + (prev7 * 0.35)) * 10.0) / 10.0;
        double spread = Math.max(1.5, Math.abs(last7 - prev7) * 0.6 + Math.sqrt(Math.max(1.0, expected7d)));
        double lowerBound = Math.max(0.0, Math.round((expected7d - spread) * 10.0) / 10.0);
        double upperBound = Math.round((expected7d + spread) * 10.0) / 10.0;

        // Time-based holdout error on last 7d vs prior baseline (prev7)
        double baselineForHoldout = prior7 > 0 ? (prev7 * 0.65 + prior7 * 0.35) : prev7;
        double holdoutAbsErr = Math.round(Math.abs(last7 - baselineForHoldout) * 100.0) / 100.0;

        List<Map<String, Object>> categoryForecasts = reports.stream()
                .filter(r -> r.getCategory() != null)
                .collect(Collectors.groupingBy(r -> r.getCategory().name()))
                .entrySet().stream()
                .map(e -> {
                    long cLast7 = e.getValue().stream().filter(r -> r.getCreatedAt() != null && !r.getCreatedAt().isBefore(sevenDaysAgo)).count();
                    long cPrev7 = e.getValue().stream().filter(r -> r.getCreatedAt() != null && !r.getCreatedAt().isBefore(fourteenDaysAgo) && r.getCreatedAt().isBefore(sevenDaysAgo)).count();
                    double exp = Math.round((cLast7 * 0.65 + cPrev7 * 0.35) * 10.0) / 10.0;
                    double catSpread = Math.max(1.0, Math.round((Math.sqrt(Math.max(1.0, exp)) + Math.abs(cLast7 - cPrev7) * 0.5) * 10.0) / 10.0);
                    return Map.<String, Object>of(
                            "category", e.getKey(),
                            "expectedNext7Days", exp,
                            "lowerBound", Math.max(0.0, Math.round((exp - catSpread) * 10.0) / 10.0),
                            "upperBound", Math.round((exp + catSpread) * 10.0) / 10.0,
                            "recent7Count", cLast7
                    );
                })
                .toList();

        List<Map<String, Object>> hotspotCells = buildHotspotCells(incidents, false);
        long recurringZones = hotspotCells.stream()
                .filter(c -> ((Number) c.get("densityCount")).intValue() >= 2)
                .count();
        List<Map<String, Object>> areasNeedingReview = hotspotCells.stream()
                .filter(c -> ((Number) c.get("unresolvedCount")).intValue() >= 2)
                .limit(5)
                .toList();

        long unresolvedRecent = incidents.stream()
                .filter(i -> i.getCreatedAt() != null && !i.getCreatedAt().isBefore(sevenDaysAgo))
                .filter(i -> i.getStatus() != IncidentStatus.RESOLVED && i.getStatus() != IncidentStatus.REJECTED)
                .count();
        long unresolvedPrev = incidents.stream()
                .filter(i -> i.getCreatedAt() != null && !i.getCreatedAt().isBefore(fourteenDaysAgo) && i.getCreatedAt().isBefore(sevenDaysAgo))
                .filter(i -> i.getStatus() != IncidentStatus.RESOLVED && i.getStatus() != IncidentStatus.REJECTED)
                .count();
        String unresolvedTrend = unresolvedRecent > unresolvedPrev
                ? "RISING"
                : (unresolvedRecent < unresolvedPrev ? "DECLINING" : "STABLE");

        Map<Integer, Long> byMonth = timestamps.stream()
                .collect(Collectors.groupingBy(t -> t.atZone(ZoneOffset.UTC).getMonthValue(), Collectors.counting()));
        Integer peakMonth = byMonth.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);

        String topCategory = incidents.stream()
                .filter(i -> i.getCategory() != null)
                .collect(Collectors.groupingBy(i -> i.getCategory().name(), Collectors.counting()))
                .entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(INSUFFICIENT_PREDICTION_MESSAGE);

        double confidence = Math.min(0.85, Math.round((0.35 + Math.min(0.5, reports.size() / 200.0)) * 100.0) / 100.0);

        out.put("predictionStatus", "AVAILABLE");
        out.put("modelType", "Statistical Moving-Average Baseline");
        out.put("expectedNext7DaysVolume", expected7d);
        out.put("predictionInterval", Map.of("lowerBound", lowerBound, "expected", expected7d, "upperBound", upperBound));
        out.put("holdoutValidation", Map.of("method", "7-day walk-forward holdout", "maeReports", holdoutAbsErr, "rmseReports", holdoutAbsErr));
        out.put("recurrenceRiskEstimate", recurringZones > 0
                ? recurringZones + " hotspot cell(s) with historical recurrence (>=2 reports)"
                : "Low spatial recurrence observed");
        out.put("seasonalPattern", byMonth.size() >= 2 && peakMonth != null
                ? "Peak observed UTC month #" + peakMonth + " (" + byMonth.get(peakMonth) + " reports)"
                : INSUFFICIENT_PREDICTION_MESSAGE);
        out.put("emergingCategoryForecast", topCategory);
        out.put("unresolvedTrendForecast", unresolvedTrend);
        out.put("areasNeedingHumanReview", areasNeedingReview);
        out.put("categoryForecasts", categoryForecasts);
        out.put("confidence", confidence);
        return out;
    }

    public Map<String, Object> getModelEvaluation(String cityId, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        List<AIAnalysis> analyses = effectiveCity == null
                ? aiAnalysisRepository.findAll()
                : aiAnalysisRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
        List<IncidentReview> reviews = effectiveCity == null
                ? reviewRepository.findAll()
                : reviewRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
        List<DuplicateSuggestion> suggestions = effectiveCity == null
                ? suggestionRepository.findAll()
                : suggestionRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);

        long total = analyses.size();
        long completed = analyses.stream().filter(a -> a.getStatus() == AIAnalysisStatus.COMPLETED).count();
        long uncertain = analyses.stream().filter(a -> a.getStatus() == AIAnalysisStatus.UNCERTAIN).count();
        long failed = analyses.stream().filter(a -> a.getStatus() == AIAnalysisStatus.FAILED || a.getStatus() == AIAnalysisStatus.UNAVAILABLE).count();

        Set<String> overriddenIncidentIds = reviews.stream()
                .filter(r -> "REVIEWER_OVERRIDE".equals(r.getActionType()))
                .map(IncidentReview::getIncidentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        long overriddenAnalyses = analyses.stream()
                .filter(a -> a.getStatus() == AIAnalysisStatus.COMPLETED && overriddenIncidentIds.contains(a.getIncidentId()))
                .count();

        Object agreementRate = completed > 0
                ? Math.round((completed - overriddenAnalyses) * 1000.0 / completed) / 10.0
                : INSUFFICIENT_DATA;
        Object overrideRate = completed > 0
                ? Math.round(overriddenAnalyses * 1000.0 / completed) / 10.0
                : INSUFFICIENT_DATA;
        Object avgConfidence = (completed + uncertain) > 0
                ? Math.round(analyses.stream()
                        .filter(a -> a.getStatus() == AIAnalysisStatus.COMPLETED || a.getStatus() == AIAnalysisStatus.UNCERTAIN)
                        .mapToDouble(AIAnalysis::getConfidence)
                        .average().orElse(0.0) * 1000.0) / 1000.0
                : INSUFFICIENT_DATA;
        Object avgLatencyMs = total > 0
                ? Math.round(analyses.stream().mapToLong(AIAnalysis::getLatencyMs).average().orElse(0.0) * 10.0) / 10.0
                : INSUFFICIENT_DATA;
        double totalCostUsd = Math.round(analyses.stream().mapToDouble(AIAnalysis::getEstimatedCostUsd).sum() * 10000.0) / 10000.0;

        long accDup = suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.ACCEPTED).count();
        long rejDup = suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.REJECTED).count();
        long pendingDup = suggestions.stream().filter(s -> s.getStatus() == DuplicateDecisionStatus.PENDING).count();
        Object dupPrecision = (accDup + rejDup) > 0
                ? Math.round(accDup * 1000.0 / (accDup + rejDup)) / 10.0
                : INSUFFICIENT_DATA;

        List<Incident> cityIncidents = effectiveCity == null
                ? incidentRepository.findAll()
                : incidentRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
        long reversedMerges = cityIncidents.stream()
                .filter(i -> i.getFusionHistory() != null)
                .flatMap(i -> i.getFusionHistory().stream())
                .filter(Incident.FusionRecord::isReversed)
                .count();

        Map<String, AICategory> humanTruthByIncident = new LinkedHashMap<>();
        Set<String> allReviewedIds = reviews.stream()
                .map(IncidentReview::getIncidentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        for (Incident inc : cityIncidents) {
            if (inc.getId() != null
                    && (inc.getMergedIntoIncidentId() == null || inc.getMergedIntoIncidentId().isBlank())
                    && inc.getCategory() != null
                    && (inc.isVerified() || allReviewedIds.contains(inc.getId()))) {
                humanTruthByIncident.put(inc.getId(), AICategory.fromIssueCategory(inc.getCategory()));
            }
        }
        Map<String, AIAnalysis> latestCompletedForTruth = new LinkedHashMap<>();
        for (AIAnalysis a : analyses) {
            if (a.getIncidentId() != null
                    && a.getStatus() == AIAnalysisStatus.COMPLETED
                    && a.getCategory() != null
                    && humanTruthByIncident.containsKey(a.getIncidentId())) {
                latestCompletedForTruth.putIfAbsent(a.getIncidentId(), a);
            }
        }
        int labelledSample = latestCompletedForTruth.size();
        boolean prF1Ready = labelledSample >= 5;
        Map<AICategory, Integer> tp = new EnumMap<>(AICategory.class);
        Map<AICategory, Integer> fp = new EnumMap<>(AICategory.class);
        Map<AICategory, Integer> fn = new EnumMap<>(AICategory.class);
        Map<AICategory, Integer> support = new EnumMap<>(AICategory.class);
        for (Map.Entry<String, AIAnalysis> entry : latestCompletedForTruth.entrySet()) {
            AICategory pred = entry.getValue().getCategory();
            AICategory truth = humanTruthByIncident.get(entry.getKey());
            support.merge(truth, 1, Integer::sum);
            if (pred == truth) {
                tp.merge(truth, 1, Integer::sum);
            } else {
                fp.merge(pred, 1, Integer::sum);
                fn.merge(truth, 1, Integer::sum);
            }
        }
        List<Map<String, Object>> prF1Rows = new ArrayList<>();
        for (AICategory cat : AICategory.values()) {
            int cTp = tp.getOrDefault(cat, 0);
            int cFp = fp.getOrDefault(cat, 0);
            int cFn = fn.getOrDefault(cat, 0);
            int cSupport = support.getOrDefault(cat, 0);
            if (cTp == 0 && cFp == 0 && cFn == 0 && cSupport == 0) continue;
            Object p = (prF1Ready && (cTp + cFp) > 0) ? Math.round(((double) cTp / (cTp + cFp)) * 1000.0) / 1000.0 : INSUFFICIENT_DATA;
            Object r = (prF1Ready && (cTp + cFn) > 0) ? Math.round(((double) cTp / (cTp + cFn)) * 1000.0) / 1000.0 : INSUFFICIENT_DATA;
            Object f1 = (p instanceof Double pd && r instanceof Double rd && (pd + rd) > 0)
                    ? Math.round((2.0 * pd * rd / (pd + rd)) * 1000.0) / 1000.0
                    : INSUFFICIENT_DATA;
            prF1Rows.add(Map.of(
                    "category", cat.name(),
                    "support", cSupport,
                    "precision", p,
                    "recall", r,
                    "f1", f1
            ));
        }

        List<Map<String, Object>> byCategory = analyses.stream()
                .filter(a -> a.getCategory() != null)
                .collect(Collectors.groupingBy(a -> a.getCategory().name()))
                .entrySet().stream()
                .map(e -> {
                    List<AIAnalysis> list = e.getValue();
                    double catConf = list.stream().mapToDouble(AIAnalysis::getConfidence).average().orElse(0.0);
                    long catOverrides = list.stream().filter(a -> overriddenIncidentIds.contains(a.getIncidentId())).count();
                    return Map.<String, Object>of(
                            "category", e.getKey(),
                            "count", list.size(),
                            "avgConfidence", Math.round(catConf * 1000.0) / 1000.0,
                            "overrideCount", catOverrides
                    );
                })
                .toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cityId", effectiveCity != null ? effectiveCity : "ALL");
        out.put("totalAnalyses", total);
        out.put("completedAnalyses", completed);
        out.put("uncertainAnalyses", uncertain);
        out.put("failedOrUnavailableAnalyses", failed);
        out.put("reviewerAgreementPercentage", agreementRate);
        out.put("reviewerOverridePercentage", overrideRate);
        out.put("averageConfidence", avgConfidence);
        out.put("confidenceDisclaimer", "AI confidence is an uncalibrated model score and is never presented as verified accuracy.");
        out.put("humanLabelledSampleSize", labelledSample);
        out.put("minimumRequiredSampleSize", 5);
        out.put("sampleAdequateForPrF1", prF1Ready);
        out.put("classificationMetricsByCategory", prF1Rows);
        out.put("averageLatencyMs", avgLatencyMs);
        out.put("estimatedTotalCostUsd", totalCostUsd);
        out.put("duplicateAcceptancePercentage", dupPrecision);
        out.put("evidenceFusionEvaluation", Map.of(
                "totalSuggestions", suggestions.size(),
                "acceptedTruePositives", accDup,
                "rejectedFalsePositives", rejDup,
                "pending", pendingDup,
                "reversedMerges", reversedMerges,
                "autoMergeEnabled", false
        ));
        long lowConf = analyses.stream().filter(a -> a.getConfidence() < 0.5).count();
        long medConf = analyses.stream().filter(a -> a.getConfidence() >= 0.5 && a.getConfidence() <= 0.8).count();
        long highConf = analyses.stream().filter(a -> a.getConfidence() > 0.8).count();
        Instant nowDrift = Instant.now();
        Instant sevenDaysDrift = nowDrift.minus(7, ChronoUnit.DAYS);
        Instant fourteenDaysDrift = nowDrift.minus(14, ChronoUnit.DAYS);
        List<AIAnalysis> recentAi = analyses.stream()
                .filter(a -> a.getCreatedAt() != null && !a.getCreatedAt().isBefore(sevenDaysDrift))
                .toList();
        List<AIAnalysis> priorAi = analyses.stream()
                .filter(a -> a.getCreatedAt() != null && !a.getCreatedAt().isBefore(fourteenDaysDrift) && a.getCreatedAt().isBefore(sevenDaysDrift))
                .toList();
        String driftStatus;
        if (recentAi.size() < 3 || priorAi.size() < 3) {
            driftStatus = INSUFFICIENT_DATA;
        } else {
            double rAvg = recentAi.stream().mapToDouble(AIAnalysis::getConfidence).average().orElse(0.0);
            double pAvg = priorAi.stream().mapToDouble(AIAnalysis::getConfidence).average().orElse(0.0);
            driftStatus = Math.abs(rAvg - pAvg) > 0.15 ? "DRIFT_DETECTED" : "STABLE";
        }
        out.put("confidenceDistribution", Map.of("low", lowConf, "medium", medConf, "high", highConf));
        out.put("dataDriftIndicator", driftStatus);
        out.put("byCategory", byCategory);
        return out;
    }

    public Map<String, Object> exportIntelligenceReport(String cityId, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        Map<String, Object> bundle = new LinkedHashMap<>();
        bundle.put("cityId", effectiveCity != null ? effectiveCity : "ALL");
        bundle.put("piiStripped", true);
        bundle.put("overview", getIntelligenceOverview(effectiveCity, null, null, caller));
        bundle.put("hotspots", getHotspots(effectiveCity, null, null, null, null, false, caller));
        bundle.put("predictions", getPredictiveAnalytics(effectiveCity, caller));
        bundle.put("modelEvaluation", getModelEvaluation(effectiveCity, caller));
        bundle.put("dataQuality", pilotOperationsService.getReportQualityMetrics(effectiveCity, caller));
        bundle.put("exportedAt", Instant.now().toString());
        return bundle;
    }

    private List<Incident> loadIncidents(String cityId) {
        return (cityId == null || cityId.isBlank())
                ? incidentRepository.findAll()
                : incidentRepository.findByCityIdOrderByCreatedAtDesc(cityId);
    }

    private List<Incident> filterByDate(List<Incident> list, Instant fromDate, Instant toDate) {
        return list.stream()
                .filter(i -> fromDate == null || (i.getCreatedAt() != null && !i.getCreatedAt().isBefore(fromDate)))
                .filter(i -> toDate == null || (i.getCreatedAt() != null && !i.getCreatedAt().isAfter(toDate)))
                .toList();
    }

    private List<Map<String, Object>> buildHotspotCells(List<Incident> incidents, boolean suppressSingletons) {
        Map<String, List<Incident>> grid = new LinkedHashMap<>();
        for (Incident inc : incidents) {
            if (inc.getLocation() == null) continue;
            // Privacy-safe ~450m spatial binning (0.004 deg grid)
            double latBucket = Math.round(inc.getLocation().getY() / 0.004) * 0.004;
            double lngBucket = Math.round(inc.getLocation().getX() / 0.004) * 0.004;
            String key = String.format("%.3f,%.3f", latBucket, lngBucket);
            grid.computeIfAbsent(key, k -> new ArrayList<>()).add(inc);
        }

        int maxDensity = grid.values().stream().mapToInt(List::size).max().orElse(1);
        return grid.entrySet().stream()
                .filter(e -> !suppressSingletons || e.getValue().size() >= 2)
                .map(e -> {
                    List<Incident> cellItems = e.getValue();
                    double lat = Math.round(cellItems.get(0).getLocation().getY() / 0.004) * 0.004;
                    double lng = Math.round(cellItems.get(0).getLocation().getX() / 0.004) * 0.004;
                    String dominantCat = cellItems.stream()
                            .filter(i -> i.getCategory() != null)
                            .collect(Collectors.groupingBy(i -> i.getCategory().name(), Collectors.counting()))
                            .entrySet().stream()
                            .max(Map.Entry.comparingByValue())
                            .map(Map.Entry::getKey)
                            .orElse("OTHER_INFRASTRUCTURE");
                    String topPriority = cellItems.stream()
                            .map(Incident::getPriority)
                            .filter(Objects::nonNull)
                            .min(Comparator.comparingInt(this::severityRank))
                            .orElse("MEDIUM");
                    long unresolvedInCell = cellItems.stream()
                            .filter(i -> i.getStatus() != IncidentStatus.RESOLVED && i.getStatus() != IncidentStatus.REJECTED)
                            .count();
                    double intensity = Math.round((cellItems.size() * 100.0 / Math.max(1, maxDensity))) / 100.0;
                    return Map.<String, Object>of(
                            "lat", Math.round(lat * 10000.0) / 10000.0,
                            "lng", Math.round(lng * 10000.0) / 10000.0,
                            "densityCount", cellItems.size(),
                            "unresolvedCount", unresolvedInCell,
                            "recurringIssueLocation", cellItems.size() >= 2,
                            "dominantCategory", dominantCat,
                            "maxSeverity", topPriority,
                            "intensity", intensity
                    );
                })
                .sorted((a, b) -> Integer.compare(
                        ((Number) b.get("densityCount")).intValue(),
                        ((Number) a.get("densityCount")).intValue()))
                .toList();
    }

    private int severityRank(String priority) {
        return switch (priority.toUpperCase()) {
            case "CRITICAL" -> 1;
            case "HIGH" -> 2;
            case "MEDIUM" -> 3;
            default -> 4;
        };
    }

    /**
     * Operational scorecard built from persisted incidents. SLA windows are transparent
     * pilot defaults, not statutory municipal service commitments.
     */
    public Map<String, Object> getOperationalImpactSnapshot(String cityId, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        List<Incident> incidents = loadIncidents(effectiveCity).stream()
                .filter(i -> i.getMergedIntoIncidentId() == null)
                .toList();
        Instant now = Instant.now();
        Map<String, Long> slaTargets = Map.of(
                "CRITICAL", 6L, "HIGH", 24L, "MEDIUM", 72L, "LOW", 168L
        );

        List<Map<String, Object>> overdueItems = new ArrayList<>();
        Map<String, List<Incident>> byWard = new TreeMap<>();
        long active = 0;
        long overdue = 0;
        long resolved = 0;
        long corroborated = 0;
        long corroboratingReports = 0;
        long verified = 0;

        for (Incident incident : incidents) {
            boolean terminal = incident.getStatus() == IncidentStatus.RESOLVED
                    || incident.getStatus() == IncidentStatus.REJECTED;
            if (terminal) {
                if (incident.getStatus() == IncidentStatus.RESOLVED) resolved++;
            } else {
                active++;
                long targetHours = slaTargets.getOrDefault(
                        incident.getPriority() == null ? "MEDIUM" : incident.getPriority().toUpperCase(), 72L);
                Instant dueAt = incident.getCreatedAt() == null
                        ? null : incident.getCreatedAt().plusSeconds(targetHours * 3600);
                if (dueAt != null && now.isAfter(dueAt)) {
                    overdue++;
                    double hoursOverdue = Math.round((now.toEpochMilli() - dueAt.toEpochMilli()) / 360000.0) / 10.0;
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("incidentId", incident.getId());
                    item.put("incidentCode", incident.getIncidentCode());
                    item.put("category", incident.getCategory() == null ? "OTHER" : incident.getCategory().name());
                    item.put("priority", incident.getPriority() == null ? "MEDIUM" : incident.getPriority());
                    item.put("status", incident.getStatus() == null ? "UNKNOWN" : incident.getStatus().name());
                    item.put("wardId", incident.getWardId() == null ? "UNASSIGNED" : incident.getWardId());
                    item.put("dueAt", dueAt.toString());
                    item.put("hoursOverdue", hoursOverdue);
                    overdueItems.add(item);
                }
            }
            String wardKey = incident.getWardId() == null || incident.getWardId().isBlank()
                    ? "UNASSIGNED" : incident.getWardId();
            byWard.computeIfAbsent(wardKey, ignored -> new ArrayList<>()).add(incident);
            int reports = Math.max(1, incident.getReportCount());
            if (reports > 1) {
                corroborated++;
                corroboratingReports += reports - 1L;
            }
            if (incident.isVerified()) verified++;
        }

        overdueItems.sort((a, b) -> Double.compare(
                ((Number) b.get("hoursOverdue")).doubleValue(),
                ((Number) a.get("hoursOverdue")).doubleValue()));
        List<Map<String, Object>> wardHealth = new ArrayList<>();
        for (Map.Entry<String, List<Incident>> entry : byWard.entrySet()) {
            List<Incident> wardIncidents = entry.getValue();
            long wardActive = wardIncidents.stream().filter(i ->
                    i.getStatus() != IncidentStatus.RESOLVED && i.getStatus() != IncidentStatus.REJECTED).count();
            long wardCritical = wardIncidents.stream().filter(i ->
                    "CRITICAL".equalsIgnoreCase(i.getPriority())).count();
            long wardOverdue = wardIncidents.stream().filter(i -> {
                if (i.getStatus() == IncidentStatus.RESOLVED || i.getStatus() == IncidentStatus.REJECTED
                        || i.getCreatedAt() == null) return false;
                long hours = slaTargets.getOrDefault(
                        i.getPriority() == null ? "MEDIUM" : i.getPriority().toUpperCase(), 72L);
                return now.isAfter(i.getCreatedAt().plusSeconds(hours * 3600));
            }).count();
            double unresolvedRate = wardIncidents.isEmpty() ? 0 : wardActive * 100.0 / wardIncidents.size();
            double criticalRate = wardIncidents.isEmpty() ? 0 : wardCritical * 100.0 / wardIncidents.size();
            double overdueRate = wardActive == 0 ? 0 : wardOverdue * 100.0 / wardActive;
            double score = Math.max(0, Math.min(100,
                    100.0 - unresolvedRate * 0.45 - criticalRate * 0.25 - overdueRate * 0.30));
            Map<String, Object> ward = new LinkedHashMap<>();
            ward.put("wardId", entry.getKey());
            ward.put("incidentCount", wardIncidents.size());
            ward.put("activeCount", wardActive);
            ward.put("overdueCount", wardOverdue);
            ward.put("criticalCount", wardCritical);
            ward.put("healthScore", Math.round(score * 10.0) / 10.0);
            ward.put("scoreLabel", score >= 80 ? "HEALTHY" : score >= 60 ? "NEEDS_ATTENTION" : "AT_RISK");
            wardHealth.add(ward);
        }
        wardHealth.sort((a, b) -> Double.compare(
                ((Number) a.get("healthScore")).doubleValue(),
                ((Number) b.get("healthScore")).doubleValue()));

        Map<String, Object> sla = new LinkedHashMap<>();
        sla.put("activeIncidents", active);
        sla.put("overdueIncidents", overdue);
        sla.put("withinTargetIncidents", Math.max(0, active - overdue));
        sla.put("onTimeRatePercent", active == 0 ? 100.0 : Math.round((active - overdue) * 1000.0 / active) / 10.0);
        sla.put("targetHoursByPriority", slaTargets);
        sla.put("overdueQueue", overdueItems.stream().limit(20).toList());
        sla.put("policyNote", "Pilot SLA defaults measured from report creation: Critical 6h, High 24h, Medium 72h, Low 168h. Configure against actual local authority commitments before operational use.");

        Map<String, Object> community = new LinkedHashMap<>();
        community.put("incidentCount", incidents.size());
        community.put("corroboratedIncidentCount", corroborated);
        community.put("additionalCommunityReports", corroboratingReports);
        community.put("corroborationRatePercent", incidents.isEmpty() ? 0.0
                : Math.round(corroborated * 1000.0 / incidents.size()) / 10.0);
        community.put("verifiedIncidentCount", verified);
        community.put("verificationRatePercent", incidents.isEmpty() ? 0.0
                : Math.round(verified * 1000.0 / incidents.size()) / 10.0);
        community.put("note", "Corroboration counts linked reports on the same incident; it is not proof of independent identity or an automated truth verdict.");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("cityId", effectiveCity);
        result.put("generatedAt", now.toString());
        result.put("sla", sla);
        result.put("wardHealth", wardHealth);
        result.put("communityEvidence", community);
        result.put("resolvedIncidents", resolved);
        result.put("methodology", "Ward health is a transparent operational index derived from unresolved share, critical-priority share, and overdue share. It is a decision-support indicator, not an official ward rating.");
        return result;
    }

}
