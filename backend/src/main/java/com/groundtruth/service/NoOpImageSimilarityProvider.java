package com.groundtruth.service;

import com.groundtruth.config.AppProperties;
import com.groundtruth.model.Report;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class NoOpImageSimilarityProvider implements ImageSimilarityProvider {

    private final AppProperties appProperties;

    public NoOpImageSimilarityProvider(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    @Override
    public boolean isConfigured() {
        return appProperties.getAi().isImageSimilarityConfigured();
    }

    @Override
    public Optional<Double> compareImages(String imageUrlA, String imageUrlB) {
        // Real external image similarity endpoint is only invoked when explicitly configured.
        // Never fabricate synthetic image similarity scores.
        return Optional.empty();
    }
}
