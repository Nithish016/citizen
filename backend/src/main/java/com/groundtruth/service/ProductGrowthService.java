package com.groundtruth.service;

import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.integration.BillingGateway;
import com.groundtruth.model.DeveloperApiKey;
import com.groundtruth.model.Report;
import com.groundtruth.model.RoadmapItem;
import com.groundtruth.model.User;
import com.groundtruth.model.WebhookSubscription;
import com.groundtruth.repository.DeveloperApiKeyRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.repository.RoadmapItemRepository;
import com.groundtruth.repository.UserRepository;
import com.groundtruth.repository.WebhookSubscriptionRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class ProductGrowthService {

    private final UserRepository userRepository;
    private final ReportRepository reportRepository;
    private final PilotOperationsService pilotOperationsService;
    private final MonitoringService monitoringService;
    private final BillingGateway billingGateway;
    private final DeveloperApiKeyRepository apiKeyRepository;
    private final WebhookSubscriptionRepository webhookRepository;
    private final RoadmapItemRepository roadmapRepository;
    private final AuditLogService auditLogService;
    private final CityAccessValidator cityAccessValidator;

    public ProductGrowthService(UserRepository userRepository,
                                ReportRepository reportRepository,
                                PilotOperationsService pilotOperationsService,
                                MonitoringService monitoringService,
                                BillingGateway billingGateway,
                                DeveloperApiKeyRepository apiKeyRepository,
                                WebhookSubscriptionRepository webhookRepository,
                                RoadmapItemRepository roadmapRepository,
                                AuditLogService auditLogService,
                                CityAccessValidator cityAccessValidator) {
        this.userRepository = userRepository;
        this.reportRepository = reportRepository;
        this.pilotOperationsService = pilotOperationsService;
        this.monitoringService = monitoringService;
        this.billingGateway = billingGateway;
        this.apiKeyRepository = apiKeyRepository;
        this.webhookRepository = webhookRepository;
        this.roadmapRepository = roadmapRepository;
        this.auditLogService = auditLogService;
        this.cityAccessValidator = cityAccessValidator;
    }

    public Map<String, Object> getPrivacyConsciousAnalytics(String cityId, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        List<User> users = effectiveCity == null ? userRepository.findAll() : userRepository.findByCityId(effectiveCity);
        List<Report> reports = effectiveCity == null
                ? reportRepository.findAll()
                : reportRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);

        Instant cutoff30d = Instant.now().minus(30, ChronoUnit.DAYS);
        long activeCitizens = users.stream().filter(User::isActive).count();
        long newRegistrations30d = users.stream()
                .filter(u -> u.getCreatedAt() != null && !u.getCreatedAt().isBefore(cutoff30d))
                .count();

        Map<String, Long> reportsPerUser = new LinkedHashMap<>();
        for (Report r : reports) {
            if (r.getReporterId() != null) {
                reportsPerUser.merge(r.getReporterId(), 1L, Long::sum);
            }
        }
        long returningUsers = reportsPerUser.values().stream().filter(c -> c >= 2).count();
        long completeReports = reports.stream().filter(r ->
                r.getDescription() != null && r.getDescription().trim().length() >= 15
                        && r.getLocation() != null
                        && r.getEvidenceIds() != null && !r.getEvidenceIds().isEmpty()).count();

        Object submissionCompletionRate = reports.isEmpty()
                ? PilotOperationsService.NOT_ENOUGH_DATA
                : Math.round((completeReports * 1000.0 / reports.size())) / 10.0;

        Map<String, Object> quality = pilotOperationsService.getReportQualityMetrics(effectiveCity, caller);
        Map<String, Object> reviewerAnalytics = pilotOperationsService.getReviewerAnalytics(effectiveCity, caller);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> reviewers = (List<Map<String, Object>>) reviewerAnalytics.get("reviewers");
        Map<String, Object> telemetry = monitoringService.getSnapshot();

        return Map.ofEntries(
                Map.entry("cityId", effectiveCity != null ? effectiveCity : "ALL"),
                Map.entry("privacyNotice", "Aggregated operational metrics only; zero cross-site cookies or individual user profiling."),
                Map.entry("activeCitizens", activeCitizens),
                Map.entry("newRegistrationsLast30Days", newRegistrations30d),
                Map.entry("returningUsers", returningUsers),
                Map.entry("reportSubmissionCompletionRate", submissionCompletionRate),
                Map.entry("reportQualityPercentage", quality.get("validReportPercentage")),
                Map.entry("aiCorrectionRate", quality.get("aiClassificationCorrectionRate")),
                Map.entry("duplicateAcceptanceRate", quality.get("duplicateSuggestionAccuracy")),
                Map.entry("activeReviewersCount", reviewers != null ? reviewers.size() : 0),
                Map.entry("uptimeMs", telemetry.get("uptimeMs")),
                Map.entry("databaseStatus", telemetry.get("databaseStatus"))
        );
    }

    public Map<String, Object> getSubscriptionCatalog() {
        return Map.of(
                "billingProvider", billingGateway.providerName(),
                "paymentConfigured", billingGateway.isPaymentConfigured(),
                "citizenReportingPolicy", "Core citizen civic reporting is permanently free and never blocked by billing status.",
                "plans", List.of(
                        billingGateway.describePlan("COMMUNITY"),
                        billingGateway.describePlan("ORGANIZATION"),
                        billingGateway.describePlan("ENTERPRISE")
                )
        );
    }

    public Map<String, Object> createDeveloperKey(String cityId, String organizationId, String label, UserPrincipal admin) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(admin, cityId);
        if (label == null || label.isBlank()) {
            throw new IllegalArgumentException("API key label is required.");
        }
        String rawSecret = "gt_dev_" + UUID.randomUUID().toString().replace("-", "");
        String prefix = rawSecret.substring(0, 14);
        String hash = sha256(rawSecret);

        DeveloperApiKey key = new DeveloperApiKey();
        key.setCityId(effectiveCity != null ? effectiveCity : "hyd-in");
        key.setOrganizationId(organizationId);
        key.setLabel(label.trim());
        key.setKeyPrefix(prefix);
        key.setKeyHash(hash);
        key.setActive(true);
        key.setCreatedBy(admin.getEmail());
        DeveloperApiKey saved = apiKeyRepository.save(key);

        auditLogService.record(saved.getCityId(), admin, "DEVELOPER_API_KEY_CREATED",
                "DeveloperApiKey", saved.getId(), Map.of("prefix", prefix));

        // Return raw secret only once upon creation; database keeps only SHA-256 hash
        return Map.of(
                "id", saved.getId(),
                "prefix", prefix,
                "secretOneTime", rawSecret,
                "cityId", saved.getCityId(),
                "active", saved.isActive()
        );
    }

    public List<Map<String, Object>> listDeveloperKeys(String cityId, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        List<DeveloperApiKey> keys = effectiveCity == null
                ? apiKeyRepository.findAll()
                : apiKeyRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
        return keys.stream().map(k -> Map.<String, Object>of(
                "id", k.getId(),
                "cityId", k.getCityId(),
                "label", k.getLabel(),
                "keyPrefix", k.getKeyPrefix(),
                "active", k.isActive(),
                "createdAt", k.getCreatedAt() != null ? k.getCreatedAt().toString() : ""
        )).toList();
    }

    public void revokeDeveloperKey(String keyId, UserPrincipal admin) {
        DeveloperApiKey key = apiKeyRepository.findById(keyId)
                .orElseThrow(() -> new ResourceNotFoundException("API key not found: " + keyId));
        cityAccessValidator.assertCanAccessCity(admin, key.getCityId());
        key.setActive(false);
        apiKeyRepository.save(key);
        auditLogService.record(key.getCityId(), admin, "DEVELOPER_API_KEY_REVOKED", "DeveloperApiKey", keyId, Map.of());
    }

    public WebhookSubscription registerWebhook(String cityId, String organizationId, String targetUrl, List<String> events, UserPrincipal admin) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(admin, cityId);
        if (targetUrl == null || !targetUrl.trim().startsWith("https://")) {
            throw new IllegalArgumentException("Webhook targetUrl must use HTTPS.");
        }
        WebhookSubscription sub = new WebhookSubscription();
        sub.setCityId(effectiveCity != null ? effectiveCity : "hyd-in");
        sub.setOrganizationId(organizationId);
        sub.setTargetUrl(targetUrl.trim());
        sub.setEvents(events != null ? events : List.of("INCIDENT_VERIFIED"));
        sub.setStatus("DISABLED_UNTIL_APPROVED");
        sub.setCreatedBy(admin.getEmail());
        WebhookSubscription saved = webhookRepository.save(sub);
        auditLogService.record(saved.getCityId(), admin, "WEBHOOK_REGISTERED", "WebhookSubscription", saved.getId(), Map.of("status", saved.getStatus()));
        return saved;
    }

    public List<WebhookSubscription> listWebhooks(String cityId, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        return effectiveCity == null
                ? webhookRepository.findAll()
                : webhookRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
    }

    public List<RoadmapItem> listPublicRoadmap() {
        return roadmapRepository.findByPublicVisibleTrueOrderByUpdatedAtDesc();
    }

    public List<RoadmapItem> listAdminRoadmap() {
        return roadmapRepository.findAllByOrderByUpdatedAtDesc();
    }

    public RoadmapItem createRoadmapItem(String category, String title, String summary, String targetVersion, String releaseNotes, boolean publicVisible, UserPrincipal admin) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Roadmap item title is required.");
        }
        RoadmapItem item = new RoadmapItem();
        item.setCategory(category != null ? category.trim().toUpperCase() : "PLANNED");
        item.setTitle(title.trim());
        item.setSummary(summary != null ? summary.trim() : "");
        item.setTargetVersion(targetVersion);
        item.setReleaseNotes(releaseNotes);
        item.setPublicVisible(publicVisible);
        item.setUpdatedBy(admin.getEmail());
        return roadmapRepository.save(item);
    }

    public RoadmapItem updateRoadmapItem(String id, String category, String releaseNotes, String targetVersion, Boolean publicVisible, UserPrincipal admin) {
        RoadmapItem item = roadmapRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap item not found: " + id));
        if (category != null && !category.isBlank()) item.setCategory(category.trim().toUpperCase());
        if (releaseNotes != null) item.setReleaseNotes(releaseNotes);
        if (targetVersion != null) item.setTargetVersion(targetVersion);
        if (publicVisible != null) item.setPublicVisible(publicVisible);
        item.setUpdatedBy(admin.getEmail());
        return roadmapRepository.save(item);
    }

    private String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
