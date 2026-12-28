package com.groundtruth.controller;

import com.groundtruth.dto.ApiResponse;
import com.groundtruth.model.RoadmapItem;
import com.groundtruth.model.WebhookSubscription;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.CommunityService;
import com.groundtruth.service.ProductGrowthService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class ProductGrowthController {

    private final ProductGrowthService growthService;

    public ProductGrowthController(ProductGrowthService growthService) {
        this.growthService = growthService;
    }

    @GetMapping("/public/community-guidelines")
    public ApiResponse<List<String>> guidelines() {
        return ApiResponse.ok(CommunityService.GUIDELINES);
    }

    @GetMapping("/public/subscriptions/plans")
    public ApiResponse<Map<String, Object>> subscriptionPlans() {
        return ApiResponse.ok(growthService.getSubscriptionCatalog());
    }

    @GetMapping("/public/roadmap")
    public ApiResponse<List<RoadmapItem>> publicRoadmap() {
        return ApiResponse.ok(growthService.listPublicRoadmap());
    }

    @GetMapping("/admin/growth/analytics")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> growthAnalytics(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(growthService.getPrivacyConsciousAnalytics(cityId, caller));
    }

    @GetMapping("/admin/developer/keys")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<List<Map<String, Object>>> listKeys(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(growthService.listDeveloperKeys(cityId, caller));
    }

    @PostMapping("/admin/developer/keys")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Map<String, Object>> createKey(
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ApiResponse.ok("API key created (store secret securely now)",
                growthService.createDeveloperKey(body.get("cityId"), body.get("organizationId"), body.get("label"), admin));
    }

    @DeleteMapping("/admin/developer/keys/{id}")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<String> revokeKey(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal admin) {
        growthService.revokeDeveloperKey(id, admin);
        return ApiResponse.ok("API key revoked", id);
    }

    @GetMapping("/admin/developer/webhooks")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<List<WebhookSubscription>> listWebhooks(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(growthService.listWebhooks(cityId, caller));
    }

    @PostMapping("/admin/developer/webhooks")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<WebhookSubscription> registerWebhook(
            @RequestBody WebhookRequest req,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ApiResponse.ok("Webhook registered (disabled until approved)",
                growthService.registerWebhook(req.cityId(), req.organizationId(), req.targetUrl(), req.events(), admin));
    }

    @GetMapping("/admin/roadmap")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<List<RoadmapItem>> adminRoadmap() {
        return ApiResponse.ok(growthService.listAdminRoadmap());
    }

    @PostMapping("/admin/roadmap")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<RoadmapItem> createRoadmap(
            @RequestBody RoadmapRequest req,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ApiResponse.ok("Roadmap item created", growthService.createRoadmapItem(
                req.category(), req.title(), req.summary(), req.targetVersion(),
                req.releaseNotes(), req.publicVisible() == null || req.publicVisible(), admin));
    }

    @PatchMapping("/admin/roadmap/{id}")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<RoadmapItem> updateRoadmap(
            @PathVariable String id,
            @RequestBody RoadmapRequest req,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ApiResponse.ok("Roadmap item updated", growthService.updateRoadmapItem(
                id, req.category(), req.releaseNotes(), req.targetVersion(), req.publicVisible(), admin));
    }

    public record WebhookRequest(
            String cityId,
            String organizationId,
            String targetUrl,
            List<String> events
    ) {}

    public record RoadmapRequest(
            String category,
            String title,
            String summary,
            String targetVersion,
            String releaseNotes,
            Boolean publicVisible
    ) {}
}
