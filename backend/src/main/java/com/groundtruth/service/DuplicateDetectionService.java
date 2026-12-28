package com.groundtruth.service;

import com.groundtruth.config.AppProperties;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.DuplicateDecisionStatus;
import com.groundtruth.model.DuplicateSuggestion;
import com.groundtruth.model.Incident;
import com.groundtruth.model.Report;
import com.groundtruth.repository.DuplicateSuggestionRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.ReportRepository;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class DuplicateDetectionService {

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "near", "this", "that", "from", "have", "been",
            "there", "here", "issue", "problem", "road", "area", "very", "much", "please"
    );

    private final ReportRepository reportRepository;
    private final IncidentRepository incidentRepository;
    private final DuplicateSuggestionRepository suggestionRepository;
    private final ImageSimilarityProvider imageSimilarityProvider;
    private final AppProperties appProperties;

    public DuplicateDetectionService(ReportRepository reportRepository,
                                     IncidentRepository incidentRepository,
                                     DuplicateSuggestionRepository suggestionRepository,
                                     ImageSimilarityProvider imageSimilarityProvider,
                                     AppProperties appProperties) {
        this.reportRepository = reportRepository;
        this.incidentRepository = incidentRepository;
        this.suggestionRepository = suggestionRepository;
        this.imageSimilarityProvider = imageSimilarityProvider;
        this.appProperties = appProperties;
    }

    public List<DuplicateSuggestion> detectForReport(Report sourceReport) {
        if (sourceReport == null || sourceReport.getLocation() == null || sourceReport.getIncidentId() == null) {
            return List.of();
        }

        Incident sourceIncident = incidentRepository.findById(sourceReport.getIncidentId()).orElse(null);
        if (sourceIncident == null || sourceIncident.getMergedIntoIncidentId() != null) {
            return List.of();
        }

        double radiusMeters = appProperties.getDuplicate().getSearchRadiusMeters();
        List<Incident> nearbyIncidents = incidentRepository.findNearby(
                sourceReport.getCityId(),
                sourceReport.getLocation().getY(),
                sourceReport.getLocation().getX(),
                radiusMeters);

        List<DuplicateSuggestion> created = new ArrayList<>();
        for (Incident candidate : nearbyIncidents) {
            if (candidate.getId().equals(sourceIncident.getId()) || candidate.getMergedIntoIncidentId() != null) {
                continue;
            }
            if (suggestionRepository.findByTargetIncidentIdAndCandidateIncidentId(
                    sourceIncident.getId(), candidate.getId()).isPresent()) {
                continue;
            }

            List<Report> candidateReports = candidate.getReportIds() != null && !candidate.getReportIds().isEmpty()
                    ? reportRepository.findAllById(candidate.getReportIds())
                    : List.of();
            Report anchorReport = candidateReports.isEmpty() ? null : candidateReports.get(0);

            Optional<DuplicateSuggestion> evaluated = evaluateCandidate(
                    sourceReport, sourceIncident, candidate, anchorReport, candidateReports);
            evaluated.ifPresent(s -> created.add(suggestionRepository.save(s)));
        }

        return created;
    }

    public Optional<DuplicateSuggestion> evaluateCandidate(Report sourceReport,
                                                           Incident sourceIncident,
                                                           Incident candidateIncident,
                                                           Report candidateAnchorReport,
                                                           List<Report> candidateReports) {
        if (sourceReport.getLocation() == null || candidateIncident.getLocation() == null) {
            return Optional.empty();
        }

        double distanceMeters = haversineMeters(
                sourceReport.getLocation().getY(), sourceReport.getLocation().getX(),
                candidateIncident.getLocation().getY(), candidateIncident.getLocation().getX()
        );
        double maxRadius = appProperties.getDuplicate().getSearchRadiusMeters();
        if (distanceMeters > maxRadius) {
            return Optional.empty();
        }

        AICategory sourceCat = resolveCategory(sourceReport, sourceIncident);
        AICategory candCat = resolveCategory(candidateAnchorReport, candidateIncident);
        boolean sameCategory = sourceCat != null && candCat != null
                && sourceCat != AICategory.UNCERTAIN
                && candCat != AICategory.UNCERTAIN
                && sourceCat == candCat;

        String candidateText = buildCandidateText(candidateIncident, candidateAnchorReport);
        double descSim = descriptionSimilarity(sourceReport.getDescription(), candidateText);
        double geoSim = Math.max(0.0, 1.0 - (distanceMeters / Math.max(50.0, maxRadius)));
        double timeSim = timeProximityScore(
                sourceReport.getCreatedAt(),
                candidateAnchorReport != null ? candidateAnchorReport.getCreatedAt() : candidateIncident.getCreatedAt()
        );

        Optional<Double> imageSimOpt = Optional.empty();
        if (imageSimilarityProvider.isConfigured()
                && sourceReport.getImageUrl() != null
                && candidateAnchorReport != null
                && candidateAnchorReport.getImageUrl() != null) {
            imageSimOpt = imageSimilarityProvider.compareImages(
                    sourceReport.getImageUrl(), candidateAnchorReport.getImageUrl());
        }

        // CRITICAL RULE: Nearby locations alone do NOT prove duplication.
        // Require either matching category OR substantial description/image evidence.
        if (!sameCategory && descSim < 0.35 && imageSimOpt.map(v -> v < 0.65).orElse(true)) {
            return Optional.empty();
        }

        double categoryScore = sameCategory ? 1.0 : 0.0;
        double composite;
        if (imageSimOpt.isPresent()) {
            composite = (0.25 * geoSim) + (0.25 * categoryScore) + (0.25 * descSim) + (0.15 * imageSimOpt.get()) + (0.10 * timeSim);
        } else {
            composite = (0.30 * geoSim) + (0.30 * categoryScore) + (0.28 * descSim) + (0.12 * timeSim);
        }

        // Penalize pure proximity when description has zero overlap and image similarity is unavailable
        if (descSim < 0.10 && imageSimOpt.isEmpty()) {
            composite = Math.min(composite, 0.52);
        }

        double roundedScore = Math.round(composite * 100.0) / 100.0;
        if (roundedScore < appProperties.getDuplicate().getMinSuggestionScore()) {
            return Optional.empty();
        }

        List<String> reasons = new ArrayList<>();
        reasons.add(String.format("Located %.1fm apart (within %.0fm cluster radius)", distanceMeters, maxRadius));
        if (sameCategory) {
            reasons.add("Matching civic issue category: " + sourceCat.name());
        } else {
            reasons.add("Different categories (" + sourceCat + " vs " + candCat + ") — flagged by textual overlap");
        }
        if (descSim >= 0.15) {
            reasons.add(String.format("Description similarity %.0f%%", descSim * 100.0));
        }
        if (timeSim >= 0.5) {
            reasons.add("Reported within active temporal window");
        }
        imageSimOpt.ifPresent(img -> reasons.add(String.format("Image similarity %.0f%%", img * 100.0)));

        List<String> refs = new ArrayList<>();
        if (sourceReport.getReferenceCode() != null) refs.add(sourceReport.getReferenceCode());
        for (Report r : candidateReports) {
            if (r.getReferenceCode() != null) refs.add(r.getReferenceCode());
        }

        DuplicateSuggestion suggestion = new DuplicateSuggestion();
        suggestion.setCityId(sourceReport.getCityId());
        suggestion.setTargetIncidentId(sourceIncident.getId());
        suggestion.setTargetIncidentCode(sourceIncident.getIncidentCode());
        suggestion.setCandidateIncidentId(candidateIncident.getId());
        suggestion.setCandidateIncidentCode(candidateIncident.getIncidentCode());
        suggestion.setSourceReportId(sourceReport.getId());
        suggestion.setSourceReportReferenceCode(sourceReport.getReferenceCode());
        suggestion.setCandidateReportId(candidateAnchorReport != null ? candidateAnchorReport.getId() : null);
        suggestion.setCandidateReportReferenceCode(candidateAnchorReport != null ? candidateAnchorReport.getReferenceCode() : null);
        suggestion.setSimilarityScore(roundedScore);
        suggestion.setDistanceMeters(Math.round(distanceMeters * 10.0) / 10.0);
        suggestion.setMatchingCategory(sameCategory);
        suggestion.setCategory(sourceCat);
        suggestion.setDescriptionSimilarityScore(Math.round(descSim * 100.0) / 100.0);
        suggestion.setTimeProximityScore(Math.round(timeSim * 100.0) / 100.0);
        suggestion.setImageSimilarityScore(imageSimOpt.orElse(null));
        suggestion.setSimilarityReasons(reasons);
        suggestion.setOriginalReportReferences(refs);
        suggestion.setStatus(DuplicateDecisionStatus.PENDING);
        return Optional.of(suggestion);
    }

    public double descriptionSimilarity(String textA, String textB) {
        Set<String> tokensA = tokenize(textA);
        Set<String> tokensB = tokenize(textB);
        if (tokensA.isEmpty() || tokensB.isEmpty()) {
            return 0.0;
        }
        Set<String> intersection = new HashSet<>(tokensA);
        intersection.retainAll(tokensB);
        Set<String> union = new HashSet<>(tokensA);
        union.addAll(tokensB);
        return union.isEmpty() ? 0.0 : (double) intersection.size() / union.size();
    }

    private Set<String> tokenize(String text) {
        if (text == null || text.isBlank()) return Set.of();
        return Arrays.stream(text.toLowerCase().replaceAll("[^a-z0-9\\s]", " ").split("\\s+"))
                .map(String::trim)
                .filter(t -> t.length() >= 3 && !STOP_WORDS.contains(t))
                .collect(Collectors.toSet());
    }

    private double timeProximityScore(Instant a, Instant b) {
        if (a == null || b == null) return 0.5;
        long hours = Math.abs(Duration.between(a, b).toHours());
        long window = Math.max(1L, appProperties.getDuplicate().getTimeWindowHours());
        if (hours >= window) return 0.0;
        return 1.0 - ((double) hours / window);
    }

    private AICategory resolveCategory(Report report, Incident incident) {
        if (report != null && report.getAiCategory() != null) return report.getAiCategory();
        if (incident != null && incident.getAiCategory() != null) return incident.getAiCategory();
        if (report != null && report.getCategory() != null) return AICategory.fromIssueCategory(report.getCategory());
        if (incident != null && incident.getCategory() != null) return AICategory.fromIssueCategory(incident.getCategory());
        return AICategory.OTHER;
    }

    private String buildCandidateText(Incident incident, Report anchor) {
        StringBuilder sb = new StringBuilder();
        if (incident.getTitle() != null) sb.append(incident.getTitle()).append(' ');
        if (incident.getSummary() != null) sb.append(incident.getSummary()).append(' ');
        if (anchor != null && anchor.getDescription() != null) sb.append(anchor.getDescription());
        return sb.toString();
    }

    public static double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
