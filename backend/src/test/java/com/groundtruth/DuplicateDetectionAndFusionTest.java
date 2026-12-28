package com.groundtruth;

import com.groundtruth.config.AppProperties;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.DuplicateDecisionStatus;
import com.groundtruth.model.DuplicateSuggestion;
import com.groundtruth.model.Evidence;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Report;
import com.groundtruth.model.Role;
import com.groundtruth.model.User;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.AuditLogRepository;
import com.groundtruth.repository.DuplicateSuggestionRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentReviewRepository;
import com.groundtruth.repository.IncidentUpdateRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.AuditLogService;
import com.groundtruth.service.DuplicateDetectionService;
import com.groundtruth.service.EvidenceFusionService;
import com.groundtruth.service.NoOpImageSimilarityProvider;
import com.groundtruth.service.PriorityScoringService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.groundtruth.model.GeoJsonPoint;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DuplicateDetectionAndFusionTest {

    private AppProperties appProperties;
    private DuplicateDetectionService detectionService;

    @BeforeEach
    void setUp() {
        appProperties = new AppProperties();
        detectionService = new DuplicateDetectionService(
                mock(ReportRepository.class),
                mock(IncidentRepository.class),
                mock(DuplicateSuggestionRepository.class),
                new NoOpImageSimilarityProvider(appProperties),
                appProperties
        );
    }

    @Test
    void detectsNearbyMatchingDuplicateWithExplainableReasons() {
        Report r1 = buildReport("rep-1", "HYD-RPT-1", "inc-1", IssueCategory.POTHOLE_ROAD,
                "Deep dangerous pothole near Madhapur metro pillar causing traffic", 17.4483, 78.3915);
        Incident inc1 = buildIncident("inc-1", "HYD-INC-1", IssueCategory.POTHOLE_ROAD, r1, 17.4483, 78.3915);

        Report r2 = buildReport("rep-2", "HYD-RPT-2", "inc-2", IssueCategory.POTHOLE_ROAD,
                "Dangerous pothole near Madhapur metro pillar blocking left lane", 17.4486, 78.3917);
        Incident inc2 = buildIncident("inc-2", "HYD-INC-2", IssueCategory.POTHOLE_ROAD, r2, 17.4486, 78.3917);

        Optional<DuplicateSuggestion> suggestion = detectionService.evaluateCandidate(
                r1, inc1, inc2, r2, List.of(r2));

        assertTrue(suggestion.isPresent());
        DuplicateSuggestion s = suggestion.get();
        assertTrue(s.getDistanceMeters() < 60.0);
        assertTrue(s.isMatchingCategory());
        assertTrue(s.getSimilarityScore() >= 0.50);
        assertEquals(DuplicateDecisionStatus.PENDING, s.getStatus());
        assertFalse(s.getSimilarityReasons().isEmpty());
        assertTrue(s.getOriginalReportReferences().contains("HYD-RPT-1"));
        assertTrue(s.getOriginalReportReferences().contains("HYD-RPT-2"));
    }

    @Test
    void doesNotFlagSimilarDescriptionAtDistantLocation() {
        Report r1 = buildReport("rep-1", "HYD-RPT-1", "inc-1", IssueCategory.POTHOLE_ROAD,
                "Deep pothole near metro station", 17.4483, 78.3915); // Madhapur
        Incident inc1 = buildIncident("inc-1", "HYD-INC-1", IssueCategory.POTHOLE_ROAD, r1, 17.4483, 78.3915);

        Report r2 = buildReport("rep-2", "HYD-RPT-2", "inc-2", IssueCategory.POTHOLE_ROAD,
                "Deep pothole near metro station", 17.4375, 78.4482); // Ameerpet (~6km away)
        Incident inc2 = buildIncident("inc-2", "HYD-INC-2", IssueCategory.POTHOLE_ROAD, r2, 17.4375, 78.4482);

        Optional<DuplicateSuggestion> suggestion = detectionService.evaluateCandidate(
                r1, inc1, inc2, r2, List.of(r2));
        assertTrue(suggestion.isEmpty());
    }

    @Test
    void nearbyAloneDifferentCategoryWithoutTextOverlapDoesNotTriggerDuplicate() {
        Report r1 = buildReport("rep-1", "HYD-RPT-1", "inc-1", IssueCategory.BROKEN_STREETLIGHT,
                "Streetlight pole dark at junction", 17.4483, 78.3915);
        Incident inc1 = buildIncident("inc-1", "HYD-INC-1", IssueCategory.BROKEN_STREETLIGHT, r1, 17.4483, 78.3915);

        Report r2 = buildReport("rep-2", "HYD-RPT-2", "inc-2", IssueCategory.GARBAGE,
                "Overflowing waste bin behind market", 17.4484, 78.3916);
        Incident inc2 = buildIncident("inc-2", "HYD-INC-2", IssueCategory.GARBAGE, r2, 17.4484, 78.3916);

        Optional<DuplicateSuggestion> suggestion = detectionService.evaluateCandidate(
                r1, inc1, inc2, r2, List.of(r2));
        assertTrue(suggestion.isEmpty());
    }

    @Test
    void supportsApprovalMergeRejectionAndMergeReversalPreservingOriginals() {
        DuplicateSuggestionRepository suggestionRepo = mock(DuplicateSuggestionRepository.class);
        IncidentRepository incidentRepo = mock(IncidentRepository.class);
        ReportRepository reportRepo = mock(ReportRepository.class);
        EvidenceRepository evidenceRepo = mock(EvidenceRepository.class);
        IncidentUpdateRepository updateRepo = mock(IncidentUpdateRepository.class);
        IncidentReviewRepository reviewRepo = mock(IncidentReviewRepository.class);
        AIAnalysisRepository aiRepo = mock(AIAnalysisRepository.class);
        AuditLogRepository auditRepo = mock(AuditLogRepository.class);

        EvidenceFusionService fusionService = new EvidenceFusionService(
                suggestionRepo, incidentRepo, reportRepo, evidenceRepo,
                updateRepo, reviewRepo, aiRepo,
                new PriorityScoringService(appProperties),
                new AuditLogService(auditRepo),
                new CityAccessValidator()
        );

        Report r1 = buildReport("rep-1", "HYD-RPT-1", "inc-1", IssueCategory.POTHOLE_ROAD, "Pothole 1", 17.44, 78.39);
        Report r2 = buildReport("rep-2", "HYD-RPT-2", "inc-2", IssueCategory.POTHOLE_ROAD, "Pothole 2", 17.44, 78.39);

        Incident target = buildIncident("inc-1", "HYD-INC-1", IssueCategory.POTHOLE_ROAD, r1, 17.44, 78.39);
        Incident candidate = buildIncident("inc-2", "HYD-INC-2", IssueCategory.POTHOLE_ROAD, r2, 17.44, 78.39);

        Evidence ev2 = new Evidence();
        ev2.setId("ev-2");
        ev2.setReportId("rep-2");
        ev2.setIncidentId("inc-2");

        DuplicateSuggestion sug = new DuplicateSuggestion();
        sug.setId("sug-1");
        sug.setCityId("hyd-in");
        sug.setTargetIncidentId("inc-1");
        sug.setCandidateIncidentId("inc-2");
        sug.setStatus(DuplicateDecisionStatus.PENDING);

        when(incidentRepo.findById("inc-1")).thenReturn(Optional.of(target));
        when(incidentRepo.findById("inc-2")).thenReturn(Optional.of(candidate));
        when(suggestionRepo.findById("sug-1")).thenReturn(Optional.of(sug));
        when(reportRepo.findAllById(any())).thenReturn(List.of(r2));
        when(evidenceRepo.findByIncidentIdOrderByUploadedAtDesc("inc-2")).thenReturn(List.of(ev2));
        when(evidenceRepo.findByIncidentIdOrderByUploadedAtDesc("inc-1")).thenReturn(List.of(ev2));
        when(incidentRepo.save(any(Incident.class))).thenAnswer(inv -> inv.getArgument(0));
        when(suggestionRepo.save(any(DuplicateSuggestion.class))).thenAnswer(inv -> inv.getArgument(0));
        when(reportRepo.save(any(Report.class))).thenAnswer(inv -> inv.getArgument(0));

        User reviewerUser = new User();
        reviewerUser.setId("rev-1");
        reviewerUser.setEmail("reviewer@ghmc.gov.in");
        reviewerUser.setRole(Role.REVIEWER);
        reviewerUser.setCityId("hyd-in");
        UserPrincipal reviewer = new UserPrincipal(reviewerUser);

        // Approve & merge
        DuplicateSuggestion approved = fusionService.reviewSuggestion("inc-1", "sug-1", "ACCEPT", "Same pothole", reviewer);
        assertEquals(DuplicateDecisionStatus.ACCEPTED, approved.getStatus());
        assertEquals(2, target.getReportCount());
        assertEquals("inc-1", r2.getIncidentId());
        assertEquals("inc-2", r2.getOriginalIncidentId());
        assertEquals("inc-1", candidate.getMergedIntoIncidentId());
        assertEquals(1, target.getFusionHistory().size());

        String mergeId = target.getFusionHistory().get(0).getMergeId();

        // Reverse incorrect merge
        Incident afterReverse = fusionService.reverseMerge("inc-1", mergeId, "Different lane", reviewer);
        assertEquals(1, afterReverse.getReportCount());
        assertNull(candidate.getMergedIntoIncidentId());
        assertEquals(IncidentStatus.SUBMITTED, candidate.getStatus());
        assertEquals("inc-2", r2.getIncidentId());
        assertTrue(afterReverse.getFusionHistory().get(0).isReversed());
        assertEquals(DuplicateDecisionStatus.REVERSED, sug.getStatus());

        // Reject suggestion path
        DuplicateSuggestion sug2 = new DuplicateSuggestion();
        sug2.setId("sug-2");
        sug2.setTargetIncidentId("inc-1");
        sug2.setCandidateIncidentId("inc-3");
        sug2.setStatus(DuplicateDecisionStatus.PENDING);
        when(suggestionRepo.findById("sug-2")).thenReturn(Optional.of(sug2));

        DuplicateSuggestion rejected = fusionService.reviewSuggestion("inc-1", "sug-2", "REJECT", "Separate issue", reviewer);
        assertEquals(DuplicateDecisionStatus.REJECTED, rejected.getStatus());
    }

    private Report buildReport(String id, String ref, String incId, IssueCategory cat, String desc, double lat, double lng) {
        Report r = new Report();
        r.setId(id);
        r.setReferenceCode(ref);
        r.setCityId("hyd-in");
        r.setIncidentId(incId);
        r.setOriginalIncidentId(incId);
        r.setCategory(cat);
        r.setAiCategory(AICategory.fromIssueCategory(cat));
        r.setDescription(desc);
        r.setLocation(new GeoJsonPoint(lng, lat));
        r.setCreatedAt(Instant.now());
        return r;
    }

    private Incident buildIncident(String id, String code, IssueCategory cat, Report r, double lat, double lng) {
        Incident i = new Incident();
        i.setId(id);
        i.setIncidentCode(code);
        i.setCityId("hyd-in");
        i.setCategory(cat);
        i.setAiCategory(AICategory.fromIssueCategory(cat));
        i.setTitle(cat.name());
        i.setSummary(r.getDescription());
        i.setLocation(new GeoJsonPoint(lng, lat));
        i.setReportIds(new ArrayList<>(List.of(r.getId())));
        i.setContributorIds(new ArrayList<>(List.of("u-1")));
        i.setReportCount(1);
        i.setCreatedAt(Instant.now());
        return i;
    }
}
