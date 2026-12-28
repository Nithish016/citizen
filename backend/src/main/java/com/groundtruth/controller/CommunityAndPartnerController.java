package com.groundtruth.controller;

import com.groundtruth.dto.ApiResponse;
import com.groundtruth.model.IncidentComment;
import com.groundtruth.model.PartnerOrganization;
import com.groundtruth.model.VolunteerObservationTask;
import com.groundtruth.model.VolunteerProfile;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.CommunityService;
import com.groundtruth.service.PartnerVolunteerService;
import org.springframework.http.ResponseEntity;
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
public class CommunityAndPartnerController {

    private final CommunityService communityService;
    private final PartnerVolunteerService partnerVolunteerService;

    public CommunityAndPartnerController(CommunityService communityService,
                                         PartnerVolunteerService partnerVolunteerService) {
        this.communityService = communityService;
        this.partnerVolunteerService = partnerVolunteerService;
    }

    // --- Community Discussion & Subscriptions ---

    @GetMapping("/public/incidents/{id}/discussion")
    public ApiResponse<Map<String, Object>> getDiscussion(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(communityService.getPublicDiscussion(id, caller));
    }

    @PostMapping("/incidents/{id}/comments")
    public ApiResponse<Map<String, Object>> postComment(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok("Comment posted",
                communityService.postComment(id, body.get("content"), caller));
    }

    @PostMapping("/incidents/{id}/comments/{commentId}/helpful")
    public ApiResponse<Map<String, Object>> markHelpful(
            @PathVariable String id,
            @PathVariable String commentId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(communityService.markHelpful(id, commentId, caller));
    }

    @PostMapping("/incidents/{id}/comments/{commentId}/flag")
    public ApiResponse<Map<String, Object>> flagComment(
            @PathVariable String id,
            @PathVariable String commentId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(communityService.flagSpam(id, commentId, caller));
    }

    @PostMapping("/incidents/{id}/subscribe")
    public ApiResponse<Map<String, Object>> subscribe(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok("Subscribed to incident updates", communityService.subscribe(id, caller));
    }

    @DeleteMapping("/incidents/{id}/subscribe")
    public ApiResponse<Map<String, Object>> unsubscribe(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok("Unsubscribed", communityService.unsubscribe(id, caller));
    }

    @GetMapping("/admin/comments/flagged")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<List<IncidentComment>> listFlaggedComments(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(communityService.listFlaggedForModeration(cityId, caller));
    }

    @PatchMapping("/admin/comments/{commentId}/moderate")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<IncidentComment> moderateComment(
            @PathVariable String commentId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal moderator) {
        return ApiResponse.ok("Comment moderated", communityService.moderateComment(
                commentId, body.get("moderationStatus"), body.get("note"), moderator));
    }

    // --- Partner Organizations ---

    @PostMapping("/partners/apply")
    public ResponseEntity<ApiResponse<PartnerOrganization>> applyPartner(
            @RequestBody PartnerApplyRequest req,
            @AuthenticationPrincipal UserPrincipal applicant) {
        return ResponseEntity.ok(ApiResponse.ok("Partner application submitted for review",
                partnerVolunteerService.applyForPartner(
                        req.cityId(), req.name(), req.partnerType(),
                        req.description(), req.contactEmail(), req.website(), applicant)));
    }

    @GetMapping("/partners/approved")
    public ApiResponse<List<Map<String, Object>>> listApprovedPartners(
            @RequestParam(required = false) String cityId) {
        return ApiResponse.ok(partnerVolunteerService.listPublicApprovedPartners(cityId));
    }

    @GetMapping("/partners/my")
    public ApiResponse<List<PartnerOrganization>> listMyPartners(
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(partnerVolunteerService.listMyOrganizations(caller));
    }

    @GetMapping("/partners/{id}/dashboard")
    public ApiResponse<Map<String, Object>> partnerDashboard(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(partnerVolunteerService.getPartnerDashboard(id, caller));
    }

    @GetMapping("/admin/partners")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<List<PartnerOrganization>> adminListPartners(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(partnerVolunteerService.listAdminPartners(cityId, caller));
    }

    @PatchMapping("/admin/partners/{id}/review")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<PartnerOrganization> reviewPartner(
            @PathVariable String id,
            @RequestBody PartnerReviewRequest req,
            @AuthenticationPrincipal UserPrincipal reviewer) {
        return ApiResponse.ok("Partner review recorded", partnerVolunteerService.reviewPartner(
                id, req.approvalStatus(), req.permissions(), req.planTier(), reviewer));
    }

    // --- Volunteer Network ---

    @PostMapping("/volunteers/register")
    public ApiResponse<VolunteerProfile> registerVolunteer(
            @RequestBody VolunteerRegisterRequest req,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok("Volunteer profile saved", partnerVolunteerService.registerOrUpdateVolunteer(
                req.cityId(), req.preferredWardIds(), req.interests(), req.skills(), caller));
    }

    @GetMapping("/volunteers/me")
    public ApiResponse<VolunteerProfile> myVolunteerProfile(@AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(partnerVolunteerService.getMyVolunteerProfile(caller));
    }

    @GetMapping("/volunteers/tasks")
    public ApiResponse<List<VolunteerObservationTask>> listTasks(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(partnerVolunteerService.listVolunteerTasks(cityId, caller));
    }

    @PostMapping("/volunteers/tasks/{id}/claim")
    public ApiResponse<VolunteerObservationTask> claimTask(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok("Task claimed", partnerVolunteerService.claimTask(id, caller));
    }

    @PostMapping("/volunteers/tasks/{id}/complete")
    public ApiResponse<VolunteerObservationTask> completeTask(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok("Observation recorded",
                partnerVolunteerService.completeTask(id, body.get("observationNote"), caller));
    }

    @PostMapping("/volunteers/{id}/report")
    public ApiResponse<VolunteerProfile> reportVolunteer(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok("Misconduct report logged",
                partnerVolunteerService.reportVolunteerMisconduct(id, body.get("reason"), caller));
    }

    @GetMapping("/admin/volunteers")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<List<Map<String, Object>>> adminListVolunteers(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(partnerVolunteerService.listAdminVolunteers(cityId, caller));
    }

    @PostMapping("/admin/volunteers/tasks")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<VolunteerObservationTask> createVolunteerTask(
            @RequestBody CreateVolunteerTaskRequest req,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ApiResponse.ok("Volunteer task created", partnerVolunteerService.createAdminTask(
                req.cityId(), req.wardId(), req.incidentId(), req.title(), req.description(), admin));
    }

    @PatchMapping("/admin/volunteers/{id}/status")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<VolunteerProfile> updateVolunteerStatus(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ApiResponse.ok("Volunteer status updated",
                partnerVolunteerService.updateVolunteerStatus(id, body.get("status"), body.get("reason"), admin));
    }

    public record PartnerApplyRequest(
            String cityId,
            String name,
            String partnerType,
            String description,
            String contactEmail,
            String website
    ) {}

    public record PartnerReviewRequest(
            String approvalStatus,
            List<String> permissions,
            String planTier
    ) {}

    public record VolunteerRegisterRequest(
            String cityId,
            List<String> preferredWardIds,
            List<String> interests,
            List<String> skills
    ) {}

    public record CreateVolunteerTaskRequest(
            String cityId,
            String wardId,
            String incidentId,
            String title,
            String description
    ) {}
}
