package com.groundtruth.integration;

import java.util.Map;

/**
 * Contract for future authorized city open-data publishing.
 */
public interface CityDataPlatformPublisher {
    boolean isAuthorized();
    void publishAggregatedCityMetrics(String cityId, Map<String, Object> anonymizedStats);
}
