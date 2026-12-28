package com.groundtruth.controller;

import com.groundtruth.config.AppProperties;
import com.groundtruth.dto.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/meta")
public class MetaController {

    private final AppProperties appProperties;

    public MetaController(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    @GetMapping("/config")
    public ApiResponse<Map<String, Object>> publicConfig() {
        AppProperties.City city = appProperties.getCity();
        AppProperties.Features features = appProperties.getFeatures();
        Map<String, Object> payload = Map.of(
                "platform", "GroundTruth AI",
                "tagline", "From Citizen Voices to Verified Ground Reality.",
                "version", appProperties.getReleaseVersion(),
                "maintenanceMode", appProperties.isMaintenanceMode(),
                "features", Map.of(
                        "aiAnalysisEnabled", features.isAiAnalysisEnabled(),
                        "predictiveAnalyticsEnabled", features.isPredictiveAnalyticsEnabled(),
                        "publicDiscussionsEnabled", features.isPublicDiscussionsEnabled(),
                        "partnerApplicationsEnabled", features.isPartnerApplicationsEnabled()
                ),
                "defaultCity", Map.of(
                        "cityId", city.getDefaultId(),
                        "name", city.getDefaultName(),
                        "state", city.getDefaultState(),
                        "country", city.getDefaultCountry(),
                        "center", Map.of("lat", city.getDefaultLat(), "lng", city.getDefaultLng())
                ),
                "categories", List.of(
                        Map.of("code", "POTHOLE_ROAD", "label", "Potholes & Damaged Roads"),
                        Map.of("code", "GARBAGE", "label", "Garbage Accumulation"),
                        Map.of("code", "WATER_LEAKAGE", "label", "Water Leakage"),
                        Map.of("code", "BLOCKED_DRAINAGE", "label", "Blocked Drainage"),
                        Map.of("code", "BROKEN_STREETLIGHT", "label", "Broken Streetlights"),
                        Map.of("code", "OTHER_INFRASTRUCTURE", "label", "Other Public Infrastructure")
                ),
                "roles", List.of("CITIZEN", "REVIEWER", "CITY_ADMIN", "PLATFORM_ADMIN")
        );
        return ApiResponse.ok(payload);
    }
}
