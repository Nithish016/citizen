package com.groundtruth.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.groundtruth.config.AppProperties;
import com.groundtruth.dto.AiDtos;
import com.groundtruth.exception.AiProviderUnavailableException;
import com.groundtruth.exception.InvalidAiResponseException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@Component
public class ConfigurableVisionAiClient implements VisionAiClient {

    private static final String SYSTEM_PROMPT = """
            You are GroundTruth AI, a strict civic infrastructure evidence analyzer.
            Analyze the citizen photo and description objectively.
            NEVER invent evidence, damage, or facts that are not clearly visible.
            If the image is blurry, too dark, obstructed, or ambiguous, set category to UNCERTAIN and explain why in uncertainties.
            If the image does not show a public/civic infrastructure problem, set isCivicIssue to false.
            Allowed category values: ROAD_DAMAGE, GARBAGE, WATER_LEAKAGE, DRAINAGE, STREETLIGHT, OTHER, UNCERTAIN.
            Allowed severity values: LOW, MEDIUM, HIGH, CRITICAL.
            Return ONLY valid JSON matching:
            {
              "isCivicIssue": boolean,
              "category": "ROAD_DAMAGE|GARBAGE|WATER_LEAKAGE|DRAINAGE|STREETLIGHT|OTHER|UNCERTAIN",
              "description": "objective summary of what is observed",
              "severity": "LOW|MEDIUM|HIGH|CRITICAL",
              "confidence": 0.0 to 1.0,
              "visibleEvidence": ["fact 1", "fact 2"],
              "uncertainties": ["uncertainty 1"],
              "suggestedActions": ["recommended municipal inspection step"]
            }
            """;

    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final AiResponseParser parser;
    private final HttpClient httpClient;

    public ConfigurableVisionAiClient(AppProperties appProperties,
                                      ObjectMapper objectMapper,
                                      AiResponseParser parser) {
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
        this.parser = parser;
        int timeoutMs = Math.max(2000, appProperties.getAi().getTimeoutMs());
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(timeoutMs))
                .build();
    }

    @Override
    public String providerName() {
        return appProperties.getAi().getProvider();
    }

    @Override
    public String modelName() {
        return appProperties.getAi().getModel();
    }

    @Override
    public boolean isConfigured() {
        return appProperties.getAi().isConfigured();
    }

    @Override
    public AiDtos.AiClassificationResult analyze(AiDtos.AiAnalysisRequest request) {
        if (!isConfigured()) {
            throw new AiProviderUnavailableException(
                    "AI provider is not configured. Set AI_PROVIDER (gemini or openai) and AI_API_KEY in backend environment variables.");
        }

        String provider = providerName().trim().toLowerCase();
        return switch (provider) {
            case "gemini" -> callGemini(request);
            case "openai" -> callOpenAi(request);
            default -> throw new AiProviderUnavailableException("Unsupported AI provider configured: " + providerName());
        };
    }

    private AiDtos.AiClassificationResult callGemini(AiDtos.AiAnalysisRequest request) {
        String baseUrl = appProperties.getAi().getBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "https://generativelanguage.googleapis.com";
        }
        String model = modelName() != null ? modelName().trim() : "gemini-flash-latest";
        if (model.startsWith("models/")) {
            model = model.substring("models/".length());
        }
        String apiKey = appProperties.getAi().getApiKey() != null
                ? appProperties.getAi().getApiKey().trim()
                : "";
        String endpoint = String.format("%s/v1beta/models/%s:generateContent?key=%s",
                baseUrl.replaceAll("/+$", ""),
                model,
                apiKey);

        String langHint = appProperties.getAi().getDefaultPromptLanguage();
        String userPrompt = "Preferred summary language (keep JSON keys & enum values in English): " + langHint
                + "\nCitizen declared category: " + request.declaredCategory()
                + "\nCitizen description: " + request.description();

        List<Object> parts = request.imageBytes() != null && request.imageBytes().length > 0
                ? List.of(
                        Map.of("text", SYSTEM_PROMPT + "\n\n" + userPrompt),
                        Map.of("inline_data", Map.of(
                                "mime_type", request.contentType() != null ? request.contentType() : "image/jpeg",
                                "data", Base64.getEncoder().encodeToString(request.imageBytes())
                        ))
                )
                : List.of(Map.of("text", SYSTEM_PROMPT + "\n\n" + userPrompt));

        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("parts", parts)),
                "generationConfig", Map.of(
                        "temperature", 0.1,
                        "responseMimeType", "application/json"
                )
        );

        String responseBody = executePostWithRetries(endpoint, body, Map.of("Content-Type", "application/json"));
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            String text = root.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText("");
            return parser.parseAndValidate(text);
        } catch (InvalidAiResponseException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new InvalidAiResponseException("Unable to extract structured result from Gemini response.", ex);
        }
    }

    private AiDtos.AiClassificationResult callOpenAi(AiDtos.AiAnalysisRequest request) {
        String baseUrl = appProperties.getAi().getBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "https://api.openai.com";
        }
        String endpoint = baseUrl.replaceAll("/+$", "") + "/v1/chat/completions";

        String langHint = appProperties.getAi().getDefaultPromptLanguage();
        String userText = "Preferred summary language (keep JSON keys & enum values in English): " + langHint
                + "\nCitizen declared category: " + request.declaredCategory()
                + "\nCitizen description: " + request.description();

        Object userContent;
        if (request.imageBytes() != null && request.imageBytes().length > 0) {
            String mime = request.contentType() != null ? request.contentType() : "image/jpeg";
            String dataUri = "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(request.imageBytes());
            userContent = List.of(
                    Map.of("type", "text", "text", userText),
                    Map.of("type", "image_url", "image_url", Map.of("url", dataUri))
            );
        } else {
            userContent = userText;
        }

        Map<String, Object> body = Map.of(
                "model", modelName(),
                "temperature", 0.1,
                "response_format", Map.of("type", "json_object"),
                "messages", List.of(
                        Map.of("role", "system", "content", SYSTEM_PROMPT),
                        Map.of("role", "user", "content", userContent)
                )
        );

        String responseBody = executePostWithRetries(endpoint, body, Map.of(
                "Content-Type", "application/json",
                "Authorization", "Bearer " + appProperties.getAi().getApiKey()
        ));

        try {
            JsonNode root = objectMapper.readTree(responseBody);
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            return parser.parseAndValidate(content);
        } catch (InvalidAiResponseException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new InvalidAiResponseException("Unable to extract structured result from OpenAI response.", ex);
        }
    }

    private String executePostWithRetries(String url, Map<String, Object> payload, Map<String, String> headers) {
        int maxAttempts = 1 + Math.max(0, appProperties.getAi().getMaxRetries());
        long backoffMs = Math.max(100L, appProperties.getAi().getRetryBackoffMs());
        AiProviderUnavailableException lastException = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return executeSinglePost(url, payload, headers);
            } catch (AiProviderUnavailableException ex) {
                lastException = ex;
                if (attempt < maxAttempts) {
                    try {
                        Thread.sleep(backoffMs * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new AiProviderUnavailableException("AI provider retry interrupted.", ie);
                    }
                }
            }
        }
        throw lastException != null ? lastException : new AiProviderUnavailableException("AI provider unavailable.");
    }

    private String executeSinglePost(String url, Map<String, Object> payload, Map<String, String> headers) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofMillis(Math.max(2000, appProperties.getAi().getTimeoutMs())))
                    .POST(HttpRequest.BodyPublishers.ofString(json));
            headers.forEach(builder::header);

            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 500 || response.statusCode() == 429) {
                throw new AiProviderUnavailableException("AI provider returned HTTP " + response.statusCode());
            }
            if (response.statusCode() >= 400) {
                String detail = "";
                try {
                    JsonNode errNode = objectMapper.readTree(response.body()).path("error").path("message");
                    if (errNode.isTextual() && !errNode.asText().isBlank()) {
                        detail = ": " + errNode.asText().trim();
                    }
                } catch (Exception ignored) {
                    // Leave detail empty if body is not JSON
                }
                throw new InvalidAiResponseException("AI provider rejected request with HTTP " + response.statusCode() + detail);
            }
            return response.body();
        } catch (HttpTimeoutException ex) {
            throw new AiProviderUnavailableException("AI provider request timed out.", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiProviderUnavailableException("AI provider request was interrupted.", ex);
        } catch (IOException ex) {
            throw new AiProviderUnavailableException("AI provider is unreachable.", ex);
        }
    }
}
