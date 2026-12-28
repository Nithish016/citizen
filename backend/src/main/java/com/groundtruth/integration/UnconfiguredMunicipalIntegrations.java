package com.groundtruth.integration;

import com.groundtruth.model.Incident;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

/**
 * Explicit unconfigured stub: never claims official government integration exists.
 */
@Component
public class UnconfiguredMunicipalIntegrations
        implements MunicipalGrievanceGateway, CityDataPlatformPublisher, OfficialNotificationGateway {

    @Override
    public String systemName() {
        return "none (no authorized municipal integration configured)";
    }

    @Override
    public boolean isAuthorized() {
        return false;
    }

    @Override
    public Optional<String> forwardVerifiedIncident(Incident incident) {
        return Optional.empty();
    }

    @Override
    public void publishAggregatedCityMetrics(String cityId, Map<String, Object> anonymizedStats) {
        // Intentionally no-op until explicit city data platform authorization is configured.
    }

    @Override
    public void sendOfficialUpdate(String cityId, String recipientChannel, String message) {
        // Intentionally no-op until official notification credentials are configured.
    }
}
