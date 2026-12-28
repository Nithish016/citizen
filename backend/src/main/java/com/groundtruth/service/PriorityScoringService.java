package com.groundtruth.service;

import com.groundtruth.config.AppProperties;
import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.Incident;
import com.groundtruth.model.SeverityLevel;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class PriorityScoringService {

    private final AppProperties appProperties;

    public PriorityScoringService(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    public PriorityAssessment calculate(Incident incident, AIAnalysis latestAnalysis) {
        double severityInput = normalizeSeverity(
                latestAnalysis != null ? latestAnalysis.getSeverity() : parseSeverity(incident.getPriority())
        );

        int reportCount = Math.max(1, incident.getReportCount());
        double corroborationInput = Math.min(100.0, 20.0 + (reportCount - 1) * 20.0);

        AICategory category = incident.getAiCategory() != null
                ? incident.getAiCategory()
                : AICategory.fromIssueCategory(incident.getCategory());
        double impactInput = estimateImpactScore(category);

        double confidenceInput = 50.0;
        if (latestAnalysis != null && latestAnalysis.getStatus() != null) {
            confidenceInput = switch (latestAnalysis.getStatus()) {
                case COMPLETED -> Math.max(0.0, Math.min(100.0, latestAnalysis.getConfidence() * 100.0));
                case UNCERTAIN -> Math.min(45.0, latestAnalysis.getConfidence() * 100.0);
                case FAILED, UNAVAILABLE -> 25.0;
            };
        }

        AppProperties.Priority w = appProperties.getPriority();
        double rawScore = (w.getSeverityWeight() * severityInput)
                + (w.getCorroborationWeight() * corroborationInput)
                + (w.getImpactWeight() * impactInput)
                + (w.getConfidenceWeight() * confidenceInput);
        double score = Math.round(Math.max(0.0, Math.min(100.0, rawScore)) * 10.0) / 10.0;

        SeverityLevel recommendedLevel = mapScoreToLevel(score);

        String explanation = String.format(
                "Weighted score %.1f/100 from Severity (%.0f × %.2f), Corroboration (%.0f × %.2f, %d report(s)), Impact (%.0f × %.2f), and Evidence Confidence (%.0f × %.2f). Internal recommendation only; not an official government priority.",
                score,
                severityInput, w.getSeverityWeight(),
                corroborationInput, w.getCorroborationWeight(), reportCount,
                impactInput, w.getImpactWeight(),
                confidenceInput, w.getConfidenceWeight()
        );

        Map<String, Object> breakdown = new LinkedHashMap<>();
        breakdown.put("score", score);
        breakdown.put("recommendedPriority", recommendedLevel.name());
        breakdown.put("disclaimer", "Internal AI/heuristic recommendation only — not an official government priority.");
        breakdown.put("formula", "0.40*Severity + 0.25*Corroboration + 0.20*Impact + 0.15*EvidenceConfidence");
        breakdown.put("factors", Map.of(
                "severity", Map.of("normalized", severityInput, "weight", w.getSeverityWeight()),
                "corroboration", Map.of("normalized", corroborationInput, "weight", w.getCorroborationWeight(), "reportCount", reportCount),
                "impact", Map.of("normalized", impactInput, "weight", w.getImpactWeight()),
                "evidenceConfidence", Map.of("normalized", confidenceInput, "weight", w.getConfidenceWeight())
        ));
        breakdown.put("explanation", explanation);

        return new PriorityAssessment(score, recommendedLevel, explanation, breakdown);
    }

    private double normalizeSeverity(SeverityLevel level) {
        if (level == null) return 50.0;
        return switch (level) {
            case LOW -> 25.0;
            case MEDIUM -> 55.0;
            case HIGH -> 80.0;
            case CRITICAL -> 100.0;
        };
    }

    private SeverityLevel parseSeverity(String priority) {
        if (priority == null || priority.isBlank()) return SeverityLevel.MEDIUM;
        try {
            return SeverityLevel.valueOf(priority.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return SeverityLevel.MEDIUM;
        }
    }

    private double estimateImpactScore(AICategory category) {
        if (category == null) return 50.0;
        return switch (category) {
            case WATER_LEAKAGE, DRAINAGE -> 85.0;
            case ROAD_DAMAGE -> 75.0;
            case STREETLIGHT -> 65.0;
            case GARBAGE -> 55.0;
            case OTHER, UNCERTAIN -> 45.0;
        };
    }

    private SeverityLevel mapScoreToLevel(double score) {
        if (score >= 82.0) return SeverityLevel.CRITICAL;
        if (score >= 65.0) return SeverityLevel.HIGH;
        if (score >= 40.0) return SeverityLevel.MEDIUM;
        return SeverityLevel.LOW;
    }

    public record PriorityAssessment(
            double score,
            SeverityLevel recommendedLevel,
            String explanation,
            Map<String, Object> breakdown
    ) {}
}
