package com.groundtruth.controller;

import com.groundtruth.config.AppProperties;
import com.groundtruth.config.CityBootstrapRunner;
import com.groundtruth.dto.ApiResponse;
import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.model.City;
import com.groundtruth.model.GeoJsonPoint;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Ward;
import com.groundtruth.repository.CityRepository;
import com.groundtruth.repository.WardRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.AuditLogService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.core.env.Environment;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/cities")
public class CityController {

    private final CityRepository cityRepository;
    private final WardRepository wardRepository;
    private final CityAccessValidator cityAccessValidator;
    private final AuditLogService auditLogService;
    private final AppProperties appProperties;
    private final Environment environment;

    public CityController(CityRepository cityRepository,
                          WardRepository wardRepository,
                          CityAccessValidator cityAccessValidator,
                          AuditLogService auditLogService,
                          AppProperties appProperties,
                          Environment environment) {
        this.cityRepository = cityRepository;
        this.wardRepository = wardRepository;
        this.cityAccessValidator = cityAccessValidator;
        this.auditLogService = auditLogService;
        this.appProperties = appProperties;
        this.environment = environment;
    }

    private boolean isExternalDbMissing() {
        String appEnv = environment.getProperty("app.env", "dev");
        String dbUrl = environment.getProperty("app.db-url-provided", "");
        return dbUrl.isBlank() && ("prod".equalsIgnoreCase(appEnv) || "staging".equalsIgnoreCase(appEnv));
    }

    @GetMapping
    @org.springframework.cache.annotation.Cacheable("cities")
    public ApiResponse<List<City>> listCities() {
        if (isExternalDbMissing()) {
            return ApiResponse.ok(CityBootstrapRunner.buildDefaultIndianCities());
        }
        List<City> cities = cityRepository.findAll();
        if (cities.isEmpty()) {
            return ApiResponse.ok(CityBootstrapRunner.buildDefaultIndianCities());
        }
        return ApiResponse.ok(cities);
    }

    @GetMapping("/{cityId}/wards")
    @org.springframework.cache.annotation.Cacheable("cityWards")
    public ApiResponse<List<Ward>> listWards(@PathVariable String cityId) {
        if (isExternalDbMissing()) {
            return ApiResponse.ok(List.of());
        }
        return ApiResponse.ok(wardRepository.findByCityId(cityId));
    }

    @PostMapping("/{cityId}/wards")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    @org.springframework.cache.annotation.CacheEvict(value = "cityWards", key = "#cityId")
    public ApiResponse<Ward> createWard(
            @PathVariable String cityId,
            @Valid @RequestBody CreateWardRequest req,
            @AuthenticationPrincipal UserPrincipal caller) {
        cityAccessValidator.assertCanAccessCity(caller, cityId);
        String code = req.code().trim().toUpperCase();
        if (wardRepository.findByCityIdAndCode(cityId, code).isPresent()) {
            throw new IllegalArgumentException("Ward code already exists in city " + cityId);
        }
        Ward ward = new Ward();
        ward.setCityId(cityId);
        ward.setCode(code);
        ward.setName(req.name().trim());
        ward.setZone(req.zone() != null ? req.zone().trim() : null);
        if (req.lat() != null && req.lng() != null) {
            validateLatLng(req.lat(), req.lng());
            ward.setCenter(new GeoJsonPoint(req.lng(), req.lat()));
        }
        if (req.boundaryGeoJson() != null) {
            validateGeoJsonBoundary(req.boundaryGeoJson());
            ward.setBoundaryGeoJson(req.boundaryGeoJson());
        }
        if (req.boundarySource() != null && !req.boundarySource().isBlank()) {
            ward.setBoundarySource(req.boundarySource().trim());
        }
        Ward saved = wardRepository.save(ward);
        auditLogService.record(cityId, caller, "WARD_CONFIGURED",
                "Ward", saved.getId(), Map.of("code", code, "name", saved.getName()));
        return ApiResponse.ok("Ward configured", saved);
    }

    @PatchMapping("/{cityId}/categories")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    @org.springframework.cache.annotation.CacheEvict(value = "cities", allEntries = true)
    public ApiResponse<City> updateEnabledCategories(
            @PathVariable String cityId,
            @Valid @RequestBody UpdateCategoriesRequest req,
            @AuthenticationPrincipal UserPrincipal caller) {
        cityAccessValidator.assertCanAccessCity(caller, cityId);
        City city = cityRepository.findByCityId(cityId)
                .orElseThrow(() -> new ResourceNotFoundException("City not found: " + cityId));
        city.setEnabledCategories(req.categories());
        City saved = cityRepository.save(city);
        auditLogService.record(cityId, caller, "CITY_CATEGORIES_UPDATED",
                "City", saved.getId(), Map.of("categories", req.categories()));
        return ApiResponse.ok("City categories updated", saved);
    }

    @PatchMapping("/{cityId}/retention")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    @org.springframework.cache.annotation.CacheEvict(value = {"cities", "publicCityStats"}, allEntries = true)
    public ApiResponse<City> updateRetentionPolicy(
            @PathVariable String cityId,
            @RequestBody Map<String, Integer> body,
            @AuthenticationPrincipal UserPrincipal caller) {
        cityAccessValidator.assertCanAccessCity(caller, cityId);
        int days = body != null && body.get("retentionDays") != null ? body.get("retentionDays") : 0;
        if (days < 30 || days > 3650) {
            throw new IllegalArgumentException("retentionDays must be between 30 and 3650 days.");
        }
        City city = cityRepository.findByCityId(cityId)
                .orElseThrow(() -> new ResourceNotFoundException("City not found: " + cityId));
        city.setRetentionDays(days);
        City saved = cityRepository.save(city);
        auditLogService.record(cityId, caller, "CITY_RETENTION_UPDATED",
                "City", saved.getId(), Map.of("retentionDays", days));
        return ApiResponse.ok("City data retention updated", saved);
    }

    @PatchMapping("/{cityId}/config")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    @org.springframework.cache.annotation.CacheEvict(value = {"cities", "publicCityStats"}, allEntries = true)
    public ApiResponse<City> updateCityConfiguration(
            @PathVariable String cityId,
            @RequestBody UpdateCityConfigRequest req,
            @AuthenticationPrincipal UserPrincipal caller) {
        cityAccessValidator.assertCanAccessCity(caller, cityId);
        City city = cityRepository.findByCityId(cityId)
                .orElseThrow(() -> new ResourceNotFoundException("City not found: " + cityId));

        if (req.defaultLanguage() != null && !req.defaultLanguage().isBlank()) {
            city.setDefaultLanguage(req.defaultLanguage().trim().toLowerCase());
        }
        if (req.supportedLanguages() != null && !req.supportedLanguages().isEmpty()) {
            city.setSupportedLanguages(req.supportedLanguages().stream()
                    .filter(s -> s != null && !s.isBlank())
                    .map(s -> s.trim().toLowerCase())
                    .distinct()
                    .toList());
        }
        if (req.reportingInstructions() != null) {
            city.setReportingInstructions(req.reportingInstructions().trim());
        }
        if (req.boundarySource() != null) {
            city.setBoundarySource(req.boundarySource().trim());
        }
        if (req.boundaryGeoJson() != null) {
            validateGeoJsonBoundary(req.boundaryGeoJson());
            city.setBoundaryGeoJson(req.boundaryGeoJson());
        }
        if (req.boundingBox() != null) {
            if (req.boundingBox().size() != 4) {
                throw new IllegalArgumentException("boundingBox must be [minLng, minLat, maxLng, maxLat].");
            }
            city.setBoundingBox(req.boundingBox());
        }
        City saved = cityRepository.save(city);
        auditLogService.record(cityId, caller, "CITY_CONFIG_UPDATED",
                "City", saved.getId(), Map.of("defaultLanguage", saved.getDefaultLanguage()));
        return ApiResponse.ok("City configuration updated", saved);
    }

    @PatchMapping("/{cityId}/status")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    @org.springframework.cache.annotation.CacheEvict(value = {"cities", "publicCityStats"}, allEntries = true)
    public ApiResponse<City> updateCityStatus(
            @PathVariable String cityId,
            @RequestBody UpdateCityStatusRequest req,
            @AuthenticationPrincipal UserPrincipal caller) {
        City city = cityRepository.findByCityId(cityId)
                .orElseThrow(() -> new ResourceNotFoundException("City not found: " + cityId));
        if (req.active() != null) {
            city.setActive(req.active());
        }
        if (req.pilotActive() != null) {
            city.setPilotActive(req.pilotActive());
        }
        City saved = cityRepository.save(city);
        auditLogService.record(cityId, caller, "CITY_STATUS_UPDATED",
                "City", saved.getId(), Map.of("active", saved.isActive(), "pilotActive", saved.isPilotActive()));
        return ApiResponse.ok("City launch status updated", saved);
    }

    @PostMapping
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    @org.springframework.cache.annotation.CacheEvict(value = "cities", allEntries = true)
    public ApiResponse<City> onboardCity(
            @Valid @RequestBody OnboardCityRequest req,
            @AuthenticationPrincipal UserPrincipal caller) {
        String normalizedId = req.cityId().trim().toLowerCase();
        if (cityRepository.findByCityId(normalizedId).isPresent()) {
            throw new IllegalArgumentException("City already exists: " + normalizedId);
        }
        validateLatLng(req.lat(), req.lng());
        City city = new City();
        city.setCityId(normalizedId);
        city.setName(req.name().trim());
        city.setState(req.state().trim());
        city.setCountry(req.country() != null && !req.country().isBlank() ? req.country().trim() : "India");
        city.setIncidentPrefix(req.incidentPrefix().trim().toUpperCase());
        city.setDefaultLanguage(req.defaultLanguage() != null && !req.defaultLanguage().isBlank()
                ? req.defaultLanguage().trim().toLowerCase() : "en");
        if (req.supportedLanguages() != null && !req.supportedLanguages().isEmpty()) {
            city.setSupportedLanguages(req.supportedLanguages().stream()
                    .filter(s -> s != null && !s.isBlank())
                    .map(s -> s.trim().toLowerCase())
                    .distinct()
                    .toList());
        } else {
            city.setSupportedLanguages(List.of(city.getDefaultLanguage()));
        }
        city.setCenter(new GeoJsonPoint(req.lng(), req.lat()));
        if (req.boundingBox() != null && req.boundingBox().size() == 4) {
            city.setBoundingBox(req.boundingBox());
        }
        if (req.boundaryGeoJson() != null) {
            validateGeoJsonBoundary(req.boundaryGeoJson());
            city.setBoundaryGeoJson(req.boundaryGeoJson());
        }
        if (req.boundarySource() != null && !req.boundarySource().isBlank()) {
            city.setBoundarySource(req.boundarySource().trim());
        }
        if (req.reportingInstructions() != null && !req.reportingInstructions().isBlank()) {
            city.setReportingInstructions(req.reportingInstructions().trim());
        }
        city.setPilotActive(Boolean.TRUE.equals(req.pilotActive()));
        city.setActive(req.active() == null || req.active());
        City saved = cityRepository.save(city);
        auditLogService.record(normalizedId, caller, "CITY_ONBOARDED",
                "City", saved.getId(), Map.of("name", saved.getName(), "state", saved.getState()));
        return ApiResponse.ok("City onboarded", saved);
    }

    private void validateLatLng(double lat, double lng) {
        if (lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw new IllegalArgumentException("Invalid latitude/longitude coordinates. GeoJSON requires [longitude, latitude].");
        }
    }

    private void validateGeoJsonBoundary(Map<String, Object> geoJson) {
        Object type = geoJson.get("type");
        if (!"Polygon".equals(type) && !"MultiPolygon".equals(type)) {
            throw new IllegalArgumentException("Verified boundaryGeoJson must have type Polygon or MultiPolygon with [longitude, latitude] coordinates.");
        }
        if (!(geoJson.get("coordinates") instanceof List<?> coords) || coords.isEmpty()) {
            throw new IllegalArgumentException("Verified boundaryGeoJson must include non-empty coordinates array.");
        }
    }

    public record CreateWardRequest(
            @NotBlank String code,
            @NotBlank String name,
            String zone,
            Double lat,
            Double lng,
            Map<String, Object> boundaryGeoJson,
            String boundarySource
    ) {}

    public record UpdateCategoriesRequest(
            @NotEmpty List<IssueCategory> categories
    ) {}

    public record UpdateCityConfigRequest(
            String defaultLanguage,
            List<String> supportedLanguages,
            String reportingInstructions,
            String boundarySource,
            Map<String, Object> boundaryGeoJson,
            List<Double> boundingBox
    ) {}

    public record UpdateCityStatusRequest(
            Boolean active,
            Boolean pilotActive
    ) {}

    public record OnboardCityRequest(
            @NotBlank String cityId,
            @NotBlank String name,
            @NotBlank String state,
            String country,
            @NotBlank String incidentPrefix,
            String defaultLanguage,
            List<String> supportedLanguages,
            double lat,
            double lng,
            List<Double> boundingBox,
            Map<String, Object> boundaryGeoJson,
            String boundarySource,
            String reportingInstructions,
            Boolean pilotActive,
            Boolean active
    ) {}
}
