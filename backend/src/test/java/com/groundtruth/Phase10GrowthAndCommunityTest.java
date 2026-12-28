package com.groundtruth;

import com.groundtruth.config.AppProperties;
import com.groundtruth.integration.UnconfiguredBillingGateway;
import com.groundtruth.model.DeveloperApiKey;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentComment;
import com.groundtruth.model.PartnerOrganization;
import com.groundtruth.model.RoadmapItem;
import com.groundtruth.model.Role;
import com.groundtruth.model.User;
import com.groundtruth.model.VolunteerObservationTask;
import com.groundtruth.model.VolunteerProfile;
import com.groundtruth.model.WebhookSubscription;
import com.groundtruth.repository.AuditLogRepository;
import com.groundtruth.repository.DeveloperApiKeyRepository;
import com.groundtruth.repository.IncidentCommentRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentSubscriptionRepository;
import com.groundtruth.repository.PartnerOrganizationRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.repository.RoadmapItemRepository;
import com.groundtruth.repository.UserRepository;
import com.groundtruth.repository.VolunteerProfileRepository;
import com.groundtruth.repository.VolunteerTaskRepository;
import com.groundtruth.repository.WebhookSubscriptionRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.AuditLogService;
import com.groundtruth.service.CommunityService;
import com.groundtruth.service.MonitoringService;
import com.groundtruth.service.PartnerVolunteerService;
import com.groundtruth.service.PilotOperationsService;
import com.groundtruth.service.ProductGrowthService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class Phase10GrowthAndCommunityTest {

    private UserPrincipal principal(String id, String email, Role role, String cityId) {
        User u = new User();
        u.setId(id);
        u.setFullName("Test User");
        u.setEmail(email);
        u.setRole(role);
        u.setCityId(cityId);
        u.setActive(true);
        return new UserPrincipal(u);
    }

    @Test
    void partnerRequiresApprovalBlocksUnapprovedDashboardAndProtectsVolunteerPrivacy() {
        PartnerOrganizationRepository partnerRepo = mock(PartnerOrganizationRepository.class);
        VolunteerProfileRepository volRepo = mock(VolunteerProfileRepository.class);
        VolunteerTaskRepository taskRepo = mock(VolunteerTaskRepository.class);
        IncidentRepository incRepo = mock(IncidentRepository.class);
        IncidentCommentRepository commentRepo = mock(IncidentCommentRepository.class);
        AuditLogRepository auditRepo = mock(AuditLogRepository.class);

        when(partnerRepo.save(any())).thenAnswer(inv -> {
            PartnerOrganization org = inv.getArgument(0);
            if (org.getId() == null) org.setId("org-1");
            return org;
        });

        PartnerVolunteerService service = new PartnerVolunteerService(
                partnerRepo, volRepo, taskRepo, incRepo, commentRepo,
                new UnconfiguredBillingGateway(), new AuditLogService(auditRepo), new CityAccessValidator());

        UserPrincipal applicant = principal("cit-1", "rwa@hyd.in", Role.CITIZEN, "hyd-in");
        PartnerOrganization pending = service.applyForPartner(
                "hyd-in", "Madhapur RWA", "RWA", "Civic watch", "rwa@hyd.in", "https://rwa.test", applicant);
        assertEquals("PENDING", pending.getApprovalStatus());

        when(partnerRepo.findById("org-1")).thenReturn(Optional.of(pending));
        assertThrows(AccessDeniedException.class, () -> service.getPartnerDashboard("org-1", applicant));

        UserPrincipal admin = principal("adm-1", "admin@hyd.in", Role.CITY_ADMIN, "hyd-in");
        PartnerOrganization approved = service.reviewPartner("org-1", "APPROVED", null, "ORGANIZATION", admin);
        assertEquals("APPROVED", approved.getApprovalStatus());
        assertEquals("INACTIVE_UNCONFIGURED", approved.getSubscriptionStatus());

        when(incRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(commentRepo.findByCityIdAndModerationStatusOrderByCreatedAtDesc("hyd-in", "VISIBLE")).thenReturn(List.of());
        Map<String, Object> dash = service.getPartnerDashboard("org-1", applicant);
        assertNotNull(dash.get("analytics"));

        // Suspended volunteer cannot claim tasks
        VolunteerProfile suspendedVol = new VolunteerProfile();
        suspendedVol.setId("vol-1");
        suspendedVol.setUserId("cit-1");
        suspendedVol.setCityId("hyd-in");
        suspendedVol.setAlias("Volunteer #it-1");
        suspendedVol.setStatus("SUSPENDED");
        when(volRepo.findByUserId("cit-1")).thenReturn(Optional.of(suspendedVol));
        assertThrows(AccessDeniedException.class, () -> service.claimTask("task-1", applicant));

        // Admin volunteer list excludes personal user emails/ids
        when(volRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(suspendedVol));
        List<Map<String, Object>> adminVols = service.listAdminVolunteers("hyd-in", admin);
        assertFalse(adminVols.get(0).containsKey("userId"));
        assertEquals("Volunteer #it-1", adminVols.get(0).get("alias"));
    }

    @Test
    void communityCommentsBlockPiiAutoFlagOnSpamAndAllowModeration() {
        IncidentRepository incRepo = mock(IncidentRepository.class);
        IncidentCommentRepository commentRepo = mock(IncidentCommentRepository.class);
        IncidentSubscriptionRepository subRepo = mock(IncidentSubscriptionRepository.class);
        AuditLogRepository auditRepo = mock(AuditLogRepository.class);

        Incident inc = new Incident();
        inc.setId("inc-1");
        inc.setCityId("hyd-in");
        when(incRepo.findById("inc-1")).thenReturn(Optional.of(inc));
        when(commentRepo.save(any())).thenAnswer(inv -> {
            IncidentComment c = inv.getArgument(0);
            if (c.getId() == null) c.setId("cmt-1");
            return c;
        });

        CommunityService service = new CommunityService(
                incRepo, commentRepo, subRepo, new AuditLogService(auditRepo), new CityAccessValidator());

        UserPrincipal citizen = principal("cit-1001", "c1@hyd.in", Role.CITIZEN, "hyd-in");
        assertThrows(IllegalArgumentException.class, () ->
                service.postComment("inc-1", "Call me at 9876543210", citizen));
        assertThrows(IllegalArgumentException.class, () ->
                service.postComment("inc-1", "Email me at leak@example.com", citizen));

        Map<String, Object> posted = service.postComment("inc-1", "Water still leaking near metro gate", citizen);
        assertEquals("Citizen #1001", posted.get("authorDisplayLabel"));

        IncidentComment comment = new IncidentComment();
        comment.setId("cmt-1");
        comment.setCityId("hyd-in");
        comment.setModerationStatus("VISIBLE");
        when(commentRepo.findById("cmt-1")).thenReturn(Optional.of(comment));

        service.flagSpam("inc-1", "cmt-1", principal("u1", "u1@t.in", Role.CITIZEN, "hyd-in"));
        service.flagSpam("inc-1", "cmt-1", principal("u2", "u2@t.in", Role.CITIZEN, "hyd-in"));
        Map<String, Object> flagged = service.flagSpam("inc-1", "cmt-1", principal("u3", "u3@t.in", Role.CITIZEN, "hyd-in"));
        assertEquals("FLAGGED", flagged.get("moderationStatus"));
    }

    @Test
    void growthAnalyticsBillingDisabledDeveloperKeysHashedAndWebhooksDisabled() {
        UserRepository userRepo = mock(UserRepository.class);
        ReportRepository reportRepo = mock(ReportRepository.class);
        PilotOperationsService pilotOps = mock(PilotOperationsService.class);
        DeveloperApiKeyRepository keyRepo = mock(DeveloperApiKeyRepository.class);
        WebhookSubscriptionRepository webhookRepo = mock(WebhookSubscriptionRepository.class);
        RoadmapItemRepository roadmapRepo = mock(RoadmapItemRepository.class);
        AuditLogRepository auditRepo = mock(AuditLogRepository.class);

        when(userRepo.findByCityId("hyd-in")).thenReturn(List.of());
        when(reportRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(pilotOps.getReportQualityMetrics(any(), any())).thenReturn(Map.of(
                "validReportPercentage", "NOT ENOUGH DATA",
                "aiClassificationCorrectionRate", "NOT ENOUGH DATA",
                "duplicateSuggestionAccuracy", "NOT ENOUGH DATA"
        ));
        when(pilotOps.getReviewerAnalytics(any(), any())).thenReturn(Map.of("reviewers", List.of()));
        when(keyRepo.save(any())).thenAnswer(inv -> {
            DeveloperApiKey k = inv.getArgument(0);
            k.setId("key-1");
            return k;
        });
        when(webhookRepo.save(any())).thenAnswer(inv -> {
            WebhookSubscription w = inv.getArgument(0);
            w.setId("wh-1");
            return w;
        });
        when(roadmapRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ProductGrowthService service = new ProductGrowthService(
                userRepo, reportRepo, pilotOps,
                new MonitoringService(new AppProperties(), new MockEnvironment()),
                new UnconfiguredBillingGateway(), keyRepo, webhookRepo, roadmapRepo,
                new AuditLogService(auditRepo), new CityAccessValidator());

        Map<String, Object> catalog = service.getSubscriptionCatalog();
        assertEquals(false, catalog.get("paymentConfigured"));

        UserPrincipal admin = principal("adm-1", "admin@hyd.in", Role.CITY_ADMIN, "hyd-in");
        Map<String, Object> analytics = service.getPrivacyConsciousAnalytics("hyd-in", admin);
        assertEquals(0L, analytics.get("activeCitizens"));

        Map<String, Object> key = service.createDeveloperKey("hyd-in", "org-1", "read-only", admin);
        assertTrue(key.get("secretOneTime").toString().startsWith("gt_dev_"));

        assertThrows(IllegalArgumentException.class, () ->
                service.registerWebhook("hyd-in", "org-1", "http://insecure.example/hook", List.of(), admin));
        WebhookSubscription hook = service.registerWebhook("hyd-in", "org-1", "https://safe.example/hook", List.of(), admin);
        assertEquals("DISABLED_UNTIL_APPROVED", hook.getStatus());

        RoadmapItem item = service.createRoadmapItem("RELEASE_NOTE", "Hyderabad Pilot v1", "Initial launch", "v1.0.0", "Notes", true, admin);
        assertEquals("RELEASE_NOTE", item.getCategory());
    }
}
