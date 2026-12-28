package com.groundtruth.service;

import java.util.Optional;

public interface ImageSimilarityProvider {
    boolean isConfigured();
    Optional<Double> compareImages(String imageUrlA, String imageUrlB);
}
