package com.groundtruth;

import com.groundtruth.config.AppProperties;
import com.groundtruth.controller.PilotEvaluationController;
import com.groundtruth.controller.PilotOperationsController;
import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.AIAnalysisStatus;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.CommunityFeedback;
import com.groundtruth.model.DuplicateDecisionStatus;
import com.groundtruth.model.DuplicateSuggestion;
import com.groundtruth.model.Evidence;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentReview;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Report;
import com.groundtruth.model.Role;
import com.groundtruth.model.User;
import com.groundtruth.model.Ward;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.CommunityFeedbackRepository;
import com.groundtruth.repository.DuplicateSuggestionRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentReviewRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.repository.WardRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.PilotEvaluationService;
import org.junit.jupiter.api.Test;
import com.groundtruth.model.GeoJsonPoint;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PilotEvaluationPhase16Test {

    private UserPrincipal principal(String id, String email, Role role, String cityId) {
        User u = new User();
        u.setId(id);
        u.setEmail(email);
        u.setPasswordHash("hash");
        u.setRole(role);
        u.setCityId(cityId);
        u.setActive(true);
        return new UserPrincipal(u);
    }

    private PilotEvaluationService createService(
            ReportRepository reportRepo,
            IncidentRepository incidentRepo,
            WardRepository wardRepo,
            AIAnalysisRepository aiRepo,
            DuplicateSuggestionRepository sugRepo,
            IncidentReviewRepository revRepo,
            EvidenceRepository evRepo,
            CommunityFeedbackRepository fbRepo) {
        AppProperties props = new AppProperties();
        return new PilotEvaluationService(
                reportRepo, incidentRepo, wardRepo, aiRepo, sugRepo, revRepo, evRepo, fbRepo,
                new CityAccessValidator(), props);
    }

    @Test
    @SuppressWarnings("unchecked")
    void returnsNotEnoughDataWithoutFabricationWhenDatabaseIsEmpty() {
        ReportRepository reportRepo = mock(ReportRepository.class);
        IncidentRepository incidentRepo = mock(IncidentRepository.class);
        WardRepository wardRepo = mock(WardRepository.class);
        AIAnalysisRepository aiRepo = mock(AIAnalysisRepository.class);
        DuplicateSuggestionRepository sugRepo = mock(DuplicateSuggestionRepository.class);
        IncidentReviewRepository revRepo = mock(IncidentReviewRepository.class);
        EvidenceRepository evRepo = mock(EvidenceRepository.class);
        CommunityFeedbackRepository fbRepo = mock(CommunityFeedbackRepository.class);

        when(reportRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(incidentRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(wardRepo.findByCityId("hyd-in")).thenReturn(List.of());
        when(aiRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(sugRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(revRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(evRepo.findByCityId("hyd-in")).thenReturn(List.of());
        when(fbRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());

        PilotEvaluationService service = createService(
                reportRepo, incidentRepo, wardRepo, aiRepo, sugRepo, revRepo, evRepo, fbRepo);
        UserPrincipal hydAdmin = principal("u-1", "admin@hyd.test", Role.CITY_ADMIN, "hyd-in");

        Map<String, Object> summary = service.getEvaluationSummary("hyd-in", null, null, null, null, null, hydAdmin);
        Map<String, Object> overview = (Map<String, Object>) summary.get("pilotOverview");
        Map<String, Object> ai = (Map<String, Object>) summary.get("aiEvaluation");
        Map<String, Object> impact = (Map<String, Object>) summary.get("civicImpact");

        assertThat(overview.get("totalReportsSubmitted")).isEqualTo(0);
        assertThat(overview.get("evidenceBackedResolutionRate")).isEqualTo(PilotEvaluationService.NOT_ENOUGH_DATA);
        assertThat(ai.get("averageModelConfidence")).isEqualTo(PilotEvaluationService.NOT_ENOUGH_DATA);
        assertThat(ai.get("sampleAdequateForPrF1")).isEqualTo(false);
        assertThat(impact.get("averageCitizenSatisfactionRating")).isEqualTo(PilotEvaluationService.NOT_ENOUGH_DATA);
    }

    @Test
    @SuppressWarnings("unchecked")
    void excludesMergedShadowAndDeletedRecordsAndRequiresResolutionProofAndMinSampleForPrF1() {
        ReportRepository reportRepo = mock(ReportRepository.class);
        IncidentRepository incidentRepo = mock(IncidentRepository.class);
        WardRepository wardRepo = mock(WardRepository.class);
        AIAnalysisRepository aiRepo = mock(AIAnalysisRepository.class);
        DuplicateSuggestionRepository sugRepo = mock(DuplicateSuggestionRepository.class);
        IncidentReviewRepository revRepo = mock(IncidentReviewRepository.class);
        EvidenceRepository evRepo = mock(EvidenceRepository.class);
        CommunityFeedbackRepository fbRepo = mock(CommunityFeedbackRepository.class);

        Instant now = Instant.now();

        Report cleanReport = new Report();
        cleanReport.setId("rep-1");
        cleanReport.setCityId("hyd-in");
        cleanReport.setWardId("w-1");
        cleanReport.setCategory(IssueCategory.POTHOLE_ROAD);
        cleanReport.setDescription("Large waterlogged pothole near Jubilee Hills junction.");
        cleanReport.setLocation(new GeoJsonPoint(78.41, 17.43));
        cleanReport.setEvidenceIds(List.of("ev-1"));
        cleanReport.setIncidentId("inc-1");
        cleanReport.setStatus("RESOLVED");
        cleanReport.setCreatedAt(now.minus(3, ChronoUnit.HOURS));

        Report deletedReport = new Report();
        deletedReport.setId("rep-del");
        deletedReport.setCityId("hyd-in");
        deletedReport.setStatus("DELETED");
        deletedReport.setCreatedAt(now.minus(2, ChronoUnit.HOURS));

        Incident canonicalResolvedWithProof = new Incident();
        canonicalResolvedWithProof.setId("inc-1");
        canonicalResolvedWithProof.setCityId("hyd-in");
        canonicalResolvedWithProof.setWardId("w-1");
        canonicalResolvedWithProof.setCategory(IssueCategory.POTHOLE_ROAD);
        canonicalResolvedWithProof.setStatus(IncidentStatus.RESOLVED);
        canonicalResolvedWithProof.setVerified(true);
        canonicalResolvedWithProof.setCreatedAt(now.minus(3, ChronoUnit.HOURS));
        canonicalResolvedWithProof.setUpdatedAt(now.minus(1, ChronoUnit.HOURS));

        Incident canonicalResolvedNoProof = new Incident();
        canonicalResolvedNoProof.setId("inc-2");
        canonicalResolvedNoProof.setCityId("hyd-in");
        canonicalResolvedNoProof.setCategory(IssueCategory.GARBAGE);
        canonicalResolvedNoProof.setStatus(IncidentStatus.RESOLVED);
        canonicalResolvedNoProof.setVerified(true);
        canonicalResolvedNoProof.setCreatedAt(now.minus(4, ChronoUnit.HOURS));
        canonicalResolvedNoProof.setUpdatedAt(now.minus(1, ChronoUnit.HOURS));

        Incident mergedShadow = new Incident();
        mergedShadow.setId("inc-shadow");
        mergedShadow.setCityId("hyd-in");
        mergedShadow.setMergedIntoIncidentId("inc-1");
        mergedShadow.setStatus(IncidentStatus.RESOLVED);
        mergedShadow.setCreatedAt(now.minus(3, ChronoUnit.HOURS));

        Ward verifiedWard = new Ward();
        verifiedWard.setId("w-1");
        verifiedWard.setCityId("hyd-in");
        verifiedWard.setCode("HYD-95");
        verifiedWard.setName("Jubilee Hills");

        Evidence citizenEv = new Evidence();
        citizenEv.setId("ev-1");
        citizenEv.setCityId("hyd-in");
        citizenEv.setReportId("rep-1");
        citizenEv.setIncidentId("inc-1");
        citizenEv.setSizeBytes(1024);
        citizenEv.setSha256Hash("abc123");
        citizenEv.setEvidenceType("CITIZEN_PHOTO");

        Evidence resProof = new Evidence();
        resProof.setId("ev-res");
        resProof.setCityId("hyd-in");
        resProof.setIncidentId("inc-1");
        resProof.setSizeBytes(2048);
        resProof.setSha256Hash("def456");
        resProof.setEvidenceType("RESOLUTION_PROOF");

        AIAnalysis ai1 = new AIAnalysis();
        ai1.setId("ai-1");
        ai1.setCityId("hyd-in");
        ai1.setIncidentId("inc-1");
        ai1.setStatus(AIAnalysisStatus.COMPLETED);
        ai1.setCategory(AICategory.ROAD_DAMAGE);
        ai1.setConfidence(0.88);
        ai1.setVisibleEvidence(List.of("Asphalt crater"));
        ai1.setCreatedAt(now.minus(3, ChronoUnit.HOURS));

        DuplicateSuggestion fpSug = new DuplicateSuggestion();
        fpSug.setId("sug-1");
        fpSug.setCityId("hyd-in");
        fpSug.setTargetIncidentId("inc-1");
        fpSug.setCandidateIncidentId("inc-2");
        fpSug.setStatus(DuplicateDecisionStatus.REJECTED);
        fpSug.setCreatedAt(now.minus(2, ChronoUnit.HOURS));

        IncidentReview rev = new IncidentReview();
        rev.setId("rev-1");
        rev.setCityId("hyd-in");
        rev.setIncidentId("inc-1");
        rev.setActionType("VERIFY");
        rev.setCreatedAt(now.minus(2, ChronoUnit.HOURS));

        CommunityFeedback fb = new CommunityFeedback();
        fb.setId("fb-1");
        fb.setCityId("hyd-in");
        fb.setFeedbackType("STATUS_UPDATE_FEEDBACK");
        fb.setRating(4);
        fb.setCreatedAt(now.minus(1, ChronoUnit.HOURS));

        when(reportRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(cleanReport, cleanReport, deletedReport));
        when(incidentRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(
                List.of(canonicalResolvedWithProof, canonicalResolvedNoProof, mergedShadow));
        when(wardRepo.findByCityId("hyd-in")).thenReturn(List.of(verifiedWard));
        when(aiRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(ai1));
        when(sugRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(fpSug));
        when(revRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(rev));
        when(evRepo.findByCityId("hyd-in")).thenReturn(List.of(citizenEv, resProof));
        when(fbRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(fb));

        PilotEvaluationService service = createService(
                reportRepo, incidentRepo, wardRepo, aiRepo, sugRepo, revRepo, evRepo, fbRepo);
        UserPrincipal hydReviewer = principal("u-2", "rev@hyd.test", Role.REVIEWER, "hyd-in");

        Map<String, Object> summary = service.getEvaluationSummary("hyd-in", null, null, null, null, null, hydReviewer);
        Map<String, Object> overview = (Map<String, Object>) summary.get("pilotOverview");
        Map<String, Object> ai = (Map<String, Object>) summary.get("aiEvaluation");
        Map<String, Object> fusion = (Map<String, Object>) summary.get("evidenceFusionEvaluation");
        Map<String, Object> impact = (Map<String, Object>) summary.get("civicImpact");
        Map<String, Object> hygiene = (Map<String, Object>) summary.get("dataHygiene");

        // Anti-double-counting & exclusion of deleted/merged shadows
        assertThat(overview.get("totalReportsSubmitted")).isEqualTo(1);
        assertThat(overview.get("uniqueCanonicalIncidents")).isEqualTo(2);
        assertThat(overview.get("evidenceBackedResolvedCount")).isEqualTo(1L);
        assertThat(overview.get("resolvedIncidentsWithoutProofCount")).isEqualTo(1L);
        assertThat(hygiene.get("excludedInvalidOrAnonymizedReports")).isEqualTo(1L);
        assertThat(hygiene.get("excludedMergedShadowIncidents")).isEqualTo(1L);

        // Verified wards mapped strictly
        assertThat((List<Map<String, Object>>) overview.get("reportsByWard")).hasSize(1);

        // AI sample gating: 1 < 5 -> precision/recall/f1 MUST say NOT ENOUGH DATA
        assertThat(ai.get("sampleAdequateForPrF1")).isEqualTo(false);
        List<Map<String, Object>> prRows = (List<Map<String, Object>>) ai.get("classificationMetricsByCategory");
        assertThat(prRows.get(0).get("precision")).isEqualTo(PilotEvaluationService.NOT_ENOUGH_DATA);

        // Evidence Fusion FP & non-auto-merge check
        assertThat(fusion.get("falsePositiveSuggestions")).isEqualTo(1L);
        assertThat(fusion.get("autoMergeEnabled")).isEqualTo(false);

        // Impact distinction: 1 with proof, 1 without proof, satisfaction avg 4.0
        assertThat(impact.get("incidentsWithDocumentedResolutionEvidence")).isEqualTo(1L);
        assertThat(impact.get("averageCitizenSatisfactionRating")).isEqualTo(4.0);
    }

    @Test
    void blocksCrossCityAccessForCityScopedAdmin() {
        PilotEvaluationService service = createService(
                mock(ReportRepository.class), mock(IncidentRepository.class), mock(WardRepository.class),
                mock(AIAnalysisRepository.class), mock(DuplicateSuggestionRepository.class),
                mock(IncidentReviewRepository.class), mock(EvidenceRepository.class), mock(CommunityFeedbackRepository.class));
        UserPrincipal hydAdmin = principal("u-1", "admin@hyd.test", Role.CITY_ADMIN, "hyd-in");

        assertThatThrownBy(() -> service.getEvaluationSummary("blr-in", null, null, null, null, null, hydAdmin))
                .isInstanceOf(AccessDeniedException.class);
    }
}
