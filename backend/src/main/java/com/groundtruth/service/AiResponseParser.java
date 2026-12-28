package com.groundtruth.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.groundtruth.dto.AiDtos;
import com.groundtruth.exception.InvalidAiResponseException;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.SeverityLevel;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class AiResponseParser {

    private final ObjectMapper objectMapper;

    public AiResponseParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public AiDtos.AiClassificationResult parseAndValidate(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            throw new InvalidAiResponseException("AI provider returned an empty response.");
        }

        String cleaned = stripMarkdownFences(rawText.trim());
        JsonNode root;
        try {
            root = objectMapper.readTree(cleaned);
        } catch (Exception ex) {
            throw new InvalidAiResponseException("AI provider returned malformed JSON.", ex);
        }

        if (!root.isObject()) {
            throw new InvalidAiResponseException("AI response must be a JSON object.");
        }

        if (!root.has("isCivicIssue") || !root.get("isCivicIssue").isBoolean()) {
            throw new InvalidAiResponseException("AI response missing boolean field 'isCivicIssue'.");
        }
        boolean isCivicIssue = root.get("isCivicIssue").asBoolean();

        AICategory category = parseCategory(root.path("category").asText(""));
        SeverityLevel severity = parseSeverity(root.path("severity").asText(""));

        String description = root.path("description").asText("").trim();
        if (description.isBlank()) {
            throw new InvalidAiResponseException("AI response missing non-empty 'description'.");
        }

        if (!root.has("confidence") || !root.get("confidence").isNumber()) {
            throw new InvalidAiResponseException("AI response missing numeric 'confidence'.");
        }
        double confidence = root.get("confidence").asDouble();
        if (Double.isNaN(confidence) || confidence < 0.0 || confidence > 1.0) {
            throw new InvalidAiResponseException("AI confidence must be between 0.0 and 1.0.");
        }

        List<String> visibleEvidence = parseStringArray(root, "visibleEvidence", true);
        List<String> uncertainties = parseStringArray(root, "uncertainties", false);
        List<String> suggestedActions = parseStringArray(root, "suggestedActions", false);

        if (!isCivicIssue && category != AICategory.UNCERTAIN && category != AICategory.OTHER) {
            category = AICategory.OTHER;
        }

        return new AiDtos.AiClassificationResult(
                isCivicIssue,
                category,
                description,
                severity,
                confidence,
                visibleEvidence,
                uncertainties,
                suggestedActions
        );
    }

    private AICategory parseCategory(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidAiResponseException("AI response missing 'category'.");
        }
        try {
            return AICategory.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new InvalidAiResponseException("Unsupported AI category: " + raw);
        }
    }

    private SeverityLevel parseSeverity(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidAiResponseException("AI response missing 'severity'.");
        }
        try {
            return SeverityLevel.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new InvalidAiResponseException("Unsupported AI severity: " + raw);
        }
    }

    private List<String> parseStringArray(JsonNode root, String field, boolean required) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            if (required) {
                throw new InvalidAiResponseException("AI response missing array field '" + field + "'.");
            }
            return List.of();
        }
        if (!node.isArray()) {
            throw new InvalidAiResponseException("Field '" + field + "' must be a JSON array.");
        }
        List<String> items = new ArrayList<>();
        for (JsonNode element : node) {
            String text = element.asText("").trim();
            if (!text.isEmpty()) {
                items.add(text);
            }
        }
        return items;
    }

    private String stripMarkdownFences(String raw) {
        if (raw.startsWith("```")) {
            int firstNewline = raw.indexOf('\n');
            int lastFence = raw.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) {
                return raw.substring(firstNewline + 1, lastFence).trim();
            }
        }
        return raw;
    }
}
