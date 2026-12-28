package com.groundtruth.service;

import com.groundtruth.config.AppProperties;
import com.groundtruth.config.CityBootstrapRunner;
import com.groundtruth.model.City;
import com.groundtruth.model.Role;
import com.groundtruth.model.User;
import com.groundtruth.repository.AuditLogRepository;
import com.groundtruth.repository.CityRepository;
import com.groundtruth.repository.DepartmentRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.repository.UserRepository;
import com.groundtruth.repository.WardRepository;
import com.groundtruth.security.UserPrincipal;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MultiCityExpansionService {

    private final CityRepository cityRepository;
    private final WardRepository wardRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final ReportRepository reportRepository;
    private final IncidentRepository incidentRepository;
    private final AuditLogRepository auditLogRepository;
    private final AppProperties appProperties;

    public MultiCityExpansionService(CityRepository cityRepository,
                                     WardRepository wardRepository,
                                     DepartmentRepository departmentRepository,
                                     UserRepository userRepository,
                                     ReportRepository reportRepository,
                                     IncidentRepository incidentRepository,
                                     AuditLogRepository auditLogRepository,
                                     AppProperties appProperties) {
        this.cityRepository = cityRepository;
        this.wardRepository = wardRepository;
        this.departmentRepository = departmentRepository;
        this.userRepository = userRepository;
        this.reportRepository = reportRepository;
        this.incidentRepository = incidentRepository;
        this.auditLogRepository = auditLogRepository;
        this.appProperties = appProperties;
    }

    public Map<String, Object> getExpansionReadiness(UserPrincipal caller) {
        boolean isPlatformAdmin = caller != null && caller.getRole() == Role.PLATFORM_ADMIN;

        List<City> storedCities = cityRepository.findAll();
        List<City> allCities = storedCities.isEmpty()
                ? CityBootstrapRunner.buildDefaultIndianCities()
                : storedCities;

        List<City> scopedCities = allCities.stream()
                .filter(c -> isPlatformAdmin || (caller != null && c.getCityId().equals(caller.getCityId())))
                .toList();

        List<Map<String, Object>> cityCards = new ArrayList<>();
        int pilotActiveCount = 0;
        int readyForPilotCount = 0;

        for (City city : scopedCities) {
            String cid = city.getCityId();
            int wardsCount = wardRepository.findByCityId(cid).size();
            int departmentsCount = departmentRepository.findByCityIdOrderByNameAsc(cid).size();
            List<User> cityUsers = userRepository.findByCityId(cid);
            long reviewersCount = cityUsers.stream().filter(u -> u.isActive() && u.getRole() == Role.REVIEWER).count();
            long cityAdminsCount = cityUsers.stream().filter(u -> u.isActive() && u.getRole() == Role.CITY_ADMIN).count();
            long reportsCount = reportRepository.countByCityId(cid);
            long incidentsCount = incidentRepository.findByCityIdOrderByCreatedAtDesc(cid).stream()
                    .filter(i -> i.getMergedIntoIncidentId() == null || i.getMergedIntoIncidentId().isBlank())
                    .count();
            long auditLogsCount = auditLogRepository.findByCityIdOrderByCreatedAtDesc(cid).size();

            boolean hasCenterAndBounds = city.getCenter() != null
                    && city.getBoundingBox() != null && city.getBoundingBox().size() == 4;
            boolean hasVerifiedWardsOrBoundary = wardsCount > 0 || (city.getBoundarySource() != null && !city.getBoundarySource().isBlank());
            boolean hasLocalStaff = reviewersCount > 0 && cityAdminsCount > 0;
            boolean hasDepartments = departmentsCount > 0;
            boolean hasRetention = city.getRetentionDays() >= 30;

            List<String> missing = new ArrayList<>();
            if (!hasCenterAndBounds) missing.add("GeoJSON center/boundingBox");
            if (!hasVerifiedWardsOrBoundary) missing.add("Verified ward dataset or boundary source");
            if (!hasDepartments) missing.add("Configured city departments");
            if (reviewersCount == 0) missing.add("Assigned REVIEWER accounts");
            if (cityAdminsCount == 0) missing.add("Assigned CITY_ADMIN account");
            if (!hasRetention) missing.add("Data retention schedule");

            String readinessStatus;
            if (city.isPilotActive() && city.isActive()) {
                readinessStatus = "PILOT_ACTIVE";
                pilotActiveCount++;
            } else if (missing.isEmpty() && city.isActive()) {
                readinessStatus = "READY_FOR_PILOT";
                readyForPilotCount++;
            } else {
                readinessStatus = "NOT_READY";
            }

            Map<String, Object> card = new LinkedHashMap<>();
            card.put("cityId", cid);
            card.put("name", city.getName());
            card.put("state", city.getState());
            card.put("country", city.getCountry());
            card.put("incidentPrefix", city.getIncidentPrefix());
            card.put("active", city.isActive());
            card.put("pilotActive", city.isPilotActive());
            card.put("readinessStatus", readinessStatus);
            card.put("defaultLanguage", city.getDefaultLanguage());
            card.put("supportedLanguages", city.getSupportedLanguages());
            card.put("enabledCategoriesCount", city.getEnabledCategories() != null ? city.getEnabledCategories().size() : 0);
            card.put("boundarySource", city.getBoundarySource() != null ? city.getBoundarySource() : "NOT_PROVIDED");
            card.put("hasVerifiedGeoBoundary", city.getBoundaryGeoJson() != null);
            card.put("reportingInstructions", city.getReportingInstructions() != null ? city.getReportingInstructions() : "");
            card.put("prerequisites", Map.of(
                    "verifiedWardsCount", wardsCount,
                    "departmentsCount", departmentsCount,
                    "reviewersCount", reviewersCount,
                    "cityAdminsCount", cityAdminsCount,
                    "hasCenterAndBounds", hasCenterAndBounds,
                    "retentionDays", city.getRetentionDays()
            ));
            card.put("activity", Map.of(
                    "reportsCount", reportsCount,
                    "canonicalIncidentsCount", incidentsCount,
                    "auditLogsCount", auditLogsCount
            ));
            card.put("missingPrerequisites", missing);
            cityCards.add(card);
        }

        Map<String, Object> scalability = new LinkedHashMap<>();
        scalability.put("architectureStyle", "Modular Monolith (Java 21 Spring Boot + Supabase PostgreSQL)");
        scalability.put("microservicesDeferred", true);
        scalability.put("microservicesRationale", "Single deployable modular monolith avoids distributed latency until load metrics justify service extraction.");
        scalability.put("publicCachingEnabled", true);
        scalability.put("cachedRegions", List.of("cities", "cityWards", "publicCityStats"));
        scalability.put("geoSpatialIndexing", "PostgreSQL bounding-box B-tree index + Haversine spatial queries with GeoJSON [longitude, latitude]");
        scalability.put("maxPageSize", 100);
        scalability.put("asyncAiProcessingEnabled", appProperties.getFeatures().isAiAnalysisEnabled());
        scalability.put("storageProvider", appProperties.getStorage().getProvider());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("generatedAt", Instant.now().toString());
        out.put("scope", isPlatformAdmin ? "GLOBAL_INDIA" : "CITY_SCOPED:" + (caller != null ? caller.getCityId() : ""));
        out.put("totalConfiguredCities", cityCards.size());
        out.put("pilotActiveCitiesCount", pilotActiveCount);
        out.put("readyForPilotCitiesCount", readyForPilotCount);
        out.put("notReadyCitiesCount", cityCards.size() - pilotActiveCount - readyForPilotCount);
        out.put("cities", cityCards);
        out.put("scalabilityAssessment", scalability);
        out.put("datasetDisclaimer",
                "Ward boundaries, city readiness, and local contacts rely strictly on verified admin-provided configuration. No government partnership is implied.");
        return out;
    }
}
