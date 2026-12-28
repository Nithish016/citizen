package com.groundtruth.dto;

import com.groundtruth.model.AIAnalysisStatus;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.SeverityLevel;

import java.time.Instant;
import java.util.List;

public final class AiDtos {

    private AiDtos() {}

    public record AiAnalysisRequest(
            String reportId,
            String description,
            String declaredCategory,
            byte[] imageBytes,
            String contentType,
            String imageUrl
    ) {}

    public record AiClassificationResult(
            boolean isCivicIssue,
            AICategory category,
            String description,
            SeverityLevel severity,
            double confidence,
            List<String> visibleEvidence,
            List<String> uncertainties,
            List<String> suggestedActions
    ) {}

    public record AIAnalysisResponse(
            String id,
            String reportId,
            String incidentId,
            String provider,
            String model,
            AIAnalysisStatus status,
            boolean isCivicIssue,
            AICategory category,
            String description,
            SeverityLevel severity,
            double confidence,
            List<String> visibleEvidence,
            List<String> uncertainties,
            List<String> suggestedActions,
            String errorMessage,
            Instant analyzedAt
    ) {}
}
