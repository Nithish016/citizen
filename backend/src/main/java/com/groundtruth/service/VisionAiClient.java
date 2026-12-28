package com.groundtruth.service;

import com.groundtruth.dto.AiDtos;

public interface VisionAiClient {
    String providerName();
    String modelName();
    boolean isConfigured();
    AiDtos.AiClassificationResult analyze(AiDtos.AiAnalysisRequest request);
}
