package com.groundtruth;

import com.groundtruth.config.AppProperties;
import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.AIAnalysisStatus;
import com.groundtruth.model.AuditLog;
import com.groundtruth.model.CommunityFeedback;
import com.groundtruth.model.DuplicateDecisionStatus;
import com.groundtruth.model.DuplicateSuggestion;
import com.groundtruth.model.Evidence;
import com.groundtruth.model.ImprovementTask;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentReview;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.PilotCampaign;
import com.groundtruth.model.PrivacyRequest;
import com.groundtruth.model.Report;
import com.groundtruth.model.Role;
import com.groundtruth.model.User;
import com.groundtruth.model.Ward;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.AuditLogRepository;
import com.groundtruth.repository.CommunityFeedbackRepository;
import com.groundtruth.repository.DuplicateSuggestionRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.ImprovementTaskRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentReviewRepository;
import com.groundtruth.repository.PilotCampaignRepository;
import com.groundtruth.repository.PrivacyRequestRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.repository.UserRepository;
import com.groundtruth.repository.WardRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.AuditLogService;
import com.groundtruth.service.MonitoringService;
import com.groundtruth.service.PilotOperationsService;
import org.junit.jupiter.api.Test;
import com.groundtruth.model.GeoJsonPoint;
import org.springframework.mock.env.MockEnvironment;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class Phase9PilotExecutionTest {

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
    void pilotCampaignRejectsUnverifiedWardsAndReturnsNotEnoughDataWhenEmpty() {
        PilotCampaignRepository pilotRepo = mock(PilotCampaignRepository.class);
        WardRepository wardRepo = mock(WardRepository.class);
        AuditLogRepository auditRepo = mock(AuditLogRepository.class);
        IncidentRepository incRepo = mock(IncidentRepository.class);
        ReportRepository rptRepo = mock(ReportRepository.class);
        EvidenceRepository evRepo = mock(EvidenceRepository.class);
        AIAnalysisRepository aiRepo = mock(AIAnalysisRepository.class);
        DuplicateSuggestionRepository dupRepo = mock(DuplicateSuggestionRepository.class);
        IncidentReviewRepository revRepo = mock(IncidentReviewRepository.class);
        CommunityFeedbackRepository fbRepo = mock(CommunityFeedbackRepository.class);
        ImprovementTaskRepository impRepo = mock(ImprovementTaskRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        PrivacyRequestRepository privRepo = mock(PrivacyRequestRepository.class);

        Ward verifiedWard = new Ward();
        verifiedWard.setId("ward-hyd-99");
        verifiedWard.setCityId("hyd-in");
        verifiedWard.setCode("HYD-99");
        when(wardRepo.findByCityId("hyd-in")).thenReturn(List.of(verifiedWard));
        when(pilotRepo.save(any())).thenAnswer(inv -> {
            PilotCampaign c = inv.getArgument(0);
            c.setId("pilot-1");
            return c;
        });

        MonitoringService monitoring = new MonitoringService(new AppProperties(), new MockEnvironment());
        PilotOperationsService service = new PilotOperationsService(
                pilotRepo, wardRepo, rptRepo, incRepo, evRepo, aiRepo, dupRepo, revRepo,
                fbRepo, impRepo, userRepo, privRepo, auditRepo, new AuditLogService(auditRepo),
                new CityAccessValidator(), monitoring);

        UserPrincipal admin = principal("adm-1", "admin@hyd.in", Role.CITY_ADMIN, "hyd-in");

        assertThrows(IllegalArgumentException.class, () -> service.createPilot(
                "hyd-in", "Invalid Ward Pilot", "", null, null, true,
                List.of("invented-ward"), List.of(), List.of(), admin));

        PilotCampaign created = service.createPilot(
                "hyd-in", "Hyderabad Ward Pilot", "Controlled test",
                Instant.now(), Instant.now().plus(30, ChronoUnit.DAYS), true,
                List.of("ward-hyd-99"), List.of("citizen@hyd.in"), List.of("rev@hyd.in"), admin);
        assertEquals("pilot-1", created.getId());
        assertEquals(List.of("ward-hyd-99"), created.getParticipatingWardIds());

        when(pilotRepo.findById("pilot-1")).thenReturn(Optional.of(created));
        when(rptRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(incRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());

        Map<String, Object> eval = service.buildPilotEvaluationReport("pilot-1", admin);
        assertEquals(0, eval.get("reportsSubmitted"));
        assertEquals(PilotOperationsService.NOT_ENOUGH_DATA, eval.get("aiCorrectionRate"));
        assertEquals(PilotOperationsService.NOT_ENOUGH_DATA, eval.get("citizenSatisfactionAverageOutOf5"));
        assertEquals(PilotOperationsService.NOT_ENOUGH_DATA, eval.get("resolutionEvidenceRate"));
    }

    @Test
    void reportQualityReviewerAnalyticsImprovementsAndMonitoringComputeFromRealRecords() {
        PilotCampaignRepository pilotRepo = mock(PilotCampaignRepository.class);
        WardRepository wardRepo = mock(WardRepository.class);
        AuditLogRepository auditRepo = mock(AuditLogRepository.class);
        IncidentRepository incRepo = mock(IncidentRepository.class);
        ReportRepository rptRepo = mock(ReportRepository.class);
        EvidenceRepository evRepo = mock(EvidenceRepository.class);
        AIAnalysisRepository aiRepo = mock(AIAnalysisRepository.class);
        DuplicateSuggestionRepository dupRepo = mock(DuplicateSuggestionRepository.class);
        IncidentReviewRepository revRepo = mock(IncidentReviewRepository.class);
        CommunityFeedbackRepository fbRepo = mock(CommunityFeedbackRepository.class);
        ImprovementTaskRepository impRepo = mock(ImprovementTaskRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        PrivacyRequestRepository privRepo = mock(PrivacyRequestRepository.class);

        Report r1 = new Report();
        r1.setId("rpt-1");
        r1.setCityId("hyd-in");
        r1.setReporterId("cit-1");
        r1.setDescription("Deep pothole near Madhapur metro station blocking lane.");
        r1.setLocation(new GeoJsonPoint(78.39, 17.44));
        r1.setEvidenceIds(List.of("ev-1"));

        Report r2 = new Report();
        r2.setId("rpt-2");
        r2.setCityId("hyd-in");
        r2.setDescription("short");

        Incident i1 = new Incident();
        i1.setId("inc-1");
        i1.setCityId("hyd-in");
        i1.setStatus(IncidentStatus.RESOLVED);
        i1.setAssignedReviewerEmail("rev@hyd.in");
        i1.setCreatedAt(Instant.now().minus(4, ChronoUnit.HOURS));

        Evidence ev1 = new Evidence();
        ev1.setId("ev-1");
        ev1.setReportId("rpt-1");
        ev1.setSha256Hash("abc123hash");
        ev1.setSizeBytes(45000);
        ev1.setEvidenceType("CITIZEN_PHOTO");

        Evidence resEv = new Evidence();
        resEv.setId("ev-res");
        resEv.setUploaderId("rev-uid");
        resEv.setEvidenceType("RESOLUTION_PROOF");

        AIAnalysis ai1 = new AIAnalysis();
        ai1.setId("ai-1");
        ai1.setStatus(AIAnalysisStatus.COMPLETED);

        DuplicateSuggestion dup1 = new DuplicateSuggestion();
        dup1.setStatus(DuplicateDecisionStatus.ACCEPTED);

        IncidentReview review1 = new IncidentReview();
        review1.setIncidentId("inc-1");
        review1.setReviewerEmail("rev@hyd.in");
        review1.setActionType("REVIEWER_OVERRIDE");
        review1.setCreatedAt(Instant.now().minus(2, ChronoUnit.HOURS));

        User revUser = new User();
        revUser.setId("rev-uid");
        revUser.setEmail("rev@hyd.in");

        when(rptRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(r1, r2));
        when(incRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(i1));
        when(evRepo.findByCityId("hyd-in")).thenReturn(List.of(ev1, resEv));
        when(aiRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(ai1));
        when(dupRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(dup1));
        when(revRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(review1));
        when(fbRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(userRepo.findByEmail("rev@hyd.in")).thenReturn(Optional.of(revUser));

        MonitoringService monitoring = new MonitoringService(new AppProperties(), new MockEnvironment());
        monitoring.recordApiError(500, "/api/v1/reports?token=secret123");
        monitoring.recordAiOutcome(false);
        monitoring.recordUploadOutcome(false);
        for (int i = 0; i < 6; i++) monitoring.recordMapTileFailure();

        Map<String, Object> snapshot = monitoring.getSnapshot();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> alerts = (List<Map<String, Object>>) snapshot.get("alerts");
        assertTrue(alerts.stream().anyMatch(a -> "API_5XX_ERRORS".equals(a.get("code"))));
        assertTrue(alerts.stream().anyMatch(a -> "MAP_TILE_FAILURES".equals(a.get("code"))));
        assertFalse(snapshot.toString().contains("secret123"), "Query tokens must never be stored in monitoring");

        PilotOperationsService service = new PilotOperationsService(
                pilotRepo, wardRepo, rptRepo, incRepo, evRepo, aiRepo, dupRepo, revRepo,
                fbRepo, impRepo, userRepo, privRepo, auditRepo, new AuditLogService(auditRepo),
                new CityAccessValidator(), monitoring);

        UserPrincipal admin = principal("adm-1", "admin@hyd.in", Role.CITY_ADMIN, "hyd-in");

        Map<String, Object> quality = service.getReportQualityMetrics("hyd-in", admin);
        assertEquals(2L, quality.get("totalReports"));
        assertEquals(1L, quality.get("incompleteSubmissions"));
        assertEquals(100.0, quality.get("duplicateSuggestionAccuracy"));
        assertEquals(100.0, quality.get("aiClassificationCorrectionRate"));
        assertEquals(50.0, quality.get("evidenceQualityPercentage"));

        Map<String, Object> reviewerAnalytics = service.getReviewerAnalytics("hyd-in", admin);
        assertNotNull(reviewerAnalytics.get("fairnessNotice"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) reviewerAnalytics.get("reviewers");
        assertEquals(1, rows.size());
        assertEquals(100.0, rows.get(0).get("reviewCompletionRate"));
        assertEquals(1L, rows.get(0).get("resolutionEvidenceSubmitted"));

        when(impRepo.save(any())).thenAnswer(inv -> {
            ImprovementTask t = inv.getArgument(0);
            t.setId("imp-1");
            return t;
        });
        when(impRepo.findById("imp-1")).thenAnswer(inv -> {
            ImprovementTask t = new ImprovementTask();
            t.setId("imp-1");
            t.setCityId("hyd-in");
            return Optional.of(t);
        });
        ImprovementTask task = service.createImprovement(
                "hyd-in", null, "Fix pin accuracy", "Improve zoom", "BUG", "HIGH", "dev@gt.in", admin);
        assertEquals(1, task.getChangeHistory().size());
        ImprovementTask updatedTask = service.updateImprovement("imp-1", "COMPLETED", null, null, "Fixed in v1", admin);
        assertEquals("COMPLETED", updatedTask.getStatus());
        assertEquals(1, updatedTask.getChangeHistory().size());
    }

    @Test
    void anonymizesAccountOnDeletionAndStripsPiiOnCityDataExport() {
        UserRepository userRepo = mock(UserRepository.class);
        ReportRepository rptRepo = mock(ReportRepository.class);
        IncidentRepository incRepo = mock(IncidentRepository.class);
        PrivacyRequestRepository privRepo = mock(PrivacyRequestRepository.class);
        AuditLogRepository auditRepo = mock(AuditLogRepository.class);

        User citizen = new User();
        citizen.setId("cit-99");
        citizen.setFullName("Sita Reddy");
        citizen.setEmail("sita@example.com");
        citizen.setPhone("+919999999999");
        citizen.setCityId("hyd-in");
        citizen.setRole(Role.CITIZEN);
        citizen.setActive(true);

        Report r = new Report();
        r.setId("rpt-99");
        r.setCityId("hyd-in");
        r.setReferenceCode("HYD-RPT-99");
        r.setReporterEmail("sita@example.com");

        PrivacyRequest req = new PrivacyRequest();
        req.setId("priv-99");
        req.setUserId("cit-99");
        req.setRequestType("DELETION");
        req.setStatus("OPEN");

        when(userRepo.findById("cit-99")).thenReturn(Optional.of(citizen));
        when(rptRepo.findByReporterIdOrderByCreatedAtDesc("cit-99")).thenReturn(List.of(r));
        when(privRepo.findByUserIdOrderByCreatedAtDesc("cit-99")).thenReturn(List.of(req));
        when(rptRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(r));
        when(incRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());

        PilotOperationsService service = new PilotOperationsService(
                mock(PilotCampaignRepository.class), mock(WardRepository.class), rptRepo, incRepo,
                mock(EvidenceRepository.class), mock(AIAnalysisRepository.class),
                mock(DuplicateSuggestionRepository.class), mock(IncidentReviewRepository.class),
                mock(CommunityFeedbackRepository.class), mock(ImprovementTaskRepository.class),
                userRepo, privRepo, auditRepo, new AuditLogService(auditRepo),
                new CityAccessValidator(), new MonitoringService(new AppProperties(), new MockEnvironment()));

        Map<String, Object> deletion = service.anonymizeAndDeleteAccount(new UserPrincipal(citizen));
        assertEquals(true, deletion.get("deleted"));
        assertFalse(citizen.isActive());
        assertEquals("Deleted User", citizen.getFullName());
        assertNull(citizen.getPhone());
        assertNull(r.getReporterEmail());
        assertEquals("COMPLETED", req.getStatus());

        UserPrincipal admin = principal("adm-1", "admin@hyd.in", Role.CITY_ADMIN, "hyd-in");
        Map<String, Object> exported = service.exportAnonymizedCityData("hyd-in", admin);
        assertEquals(true, exported.get("piiStripped"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> exportedReports = (List<Map<String, Object>>) exported.get("reports");
        assertFalse(exportedReports.get(0).containsKey("reporterEmail"));
    }
}
