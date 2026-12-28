package com.groundtruth;

import com.groundtruth.config.AppProperties;
import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.AIAnalysisStatus;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Report;
import com.groundtruth.model.Role;
import com.groundtruth.model.User;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.CityRepository;
import com.groundtruth.repository.DuplicateSuggestionRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentReviewRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.repository.WardRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.AuditLogService;
import com.groundtruth.service.CivicIntelligenceService;
import com.groundtruth.service.PilotOperationsService;
import com.groundtruth.service.PredictiveDecisionSupportService;
import org.junit.jupiter.api.Test;
import com.groundtruth.model.GeoJsonPoint;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PredictiveIntelligencePhase18Test {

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

    @Test
    @SuppressWarnings("unchecked")
    void returnsInsufficientDataMessageWhenHistoryIsSparseAndComputesValidatedForecastWhenAdequate() {
        IncidentRepository incRepo = mock(IncidentRepository.class);
        ReportRepository repRepo = mock(ReportRepository.class);
        AIAnalysisRepository aiRepo = mock(AIAnalysisRepository.class);
        IncidentReviewRepository revRepo = mock(IncidentReviewRepository.class);
        DuplicateSuggestionRepository sugRepo = mock(DuplicateSuggestionRepository.class);
        WardRepository wardRepo = mock(WardRepository.class);

        CivicIntelligenceService service = new CivicIntelligenceService(
                incRepo, repRepo, aiRepo, revRepo, sugRepo, wardRepo,
                new CityAccessValidator(), mock(PilotOperationsService.class));

        UserPrincipal hydAdmin = principal("a-1", "admin@hyd.test", Role.CITY_ADMIN, "hyd-in");

        when(repRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(incRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());

        Map<String, Object> sparsePred = service.getPredictiveAnalytics("hyd-in", hydAdmin);
        assertThat(sparsePred.get("predictionStatus")).isEqualTo(CivicIntelligenceService.INSUFFICIENT_DATA);
        assertThat(sparsePred.get("message")).isEqualTo("Insufficient data for reliable prediction.");

        Instant now = Instant.now();
        List<Report> adequateReports = new ArrayList<>();
        List<Incident> adequateIncidents = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            Report r = new Report();
            r.setId("rep-" + i);
            r.setCityId("hyd-in");
            r.setCategory(IssueCategory.POTHOLE_ROAD);
            r.setCreatedAt(now.minus(i * 2L, ChronoUnit.DAYS));
            adequateReports.add(r);

            Incident inc = new Incident();
            inc.setId("inc-" + i);
            inc.setCityId("hyd-in");
            inc.setCategory(IssueCategory.POTHOLE_ROAD);
            inc.setStatus(i < 4 ? IncidentStatus.SUBMITTED : IncidentStatus.CONFIRMED);
            inc.setLocation(new GeoJsonPoint(78.4867, 17.3850));
            inc.setCreatedAt(now.minus(i * 2L, ChronoUnit.DAYS));
            adequateIncidents.add(inc);
        }

        when(repRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(adequateReports);
        when(incRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(adequateIncidents);

        Map<String, Object> validPred = service.getPredictiveAnalytics("hyd-in", hydAdmin);
        assertThat(validPred.get("predictionStatus")).isEqualTo("AVAILABLE");
        assertThat((Map<String, Object>) validPred.get("predictionInterval")).containsKeys("lowerBound", "expected", "upperBound");
        assertThat((Map<String, Object>) validPred.get("holdoutValidation")).containsKeys("maeReports", "rmseReports");
        assertThat((List<Map<String, Object>>) validPred.get("categoryForecasts")).isNotEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void detectsPotentialEmergingPatternAndSuppressesSingletonHotspotsOnPublicEndpoint() {
        IncidentRepository incRepo = mock(IncidentRepository.class);
        CivicIntelligenceService service = new CivicIntelligenceService(
                incRepo, mock(ReportRepository.class), mock(AIAnalysisRepository.class),
                mock(IncidentReviewRepository.class), mock(DuplicateSuggestionRepository.class),
                mock(WardRepository.class), new CityAccessValidator(), mock(PilotOperationsService.class));

        Instant now = Instant.now();
        Incident singleton = new Incident();
        singleton.setId("inc-single");
        singleton.setCityId("hyd-in");
        singleton.setCategory(IssueCategory.BLOCKED_DRAINAGE);
        singleton.setLocation(new GeoJsonPoint(78.30, 17.30));
        singleton.setCreatedAt(now.minus(1, ChronoUnit.DAYS));

        Incident spikeA = new Incident();
        spikeA.setId("inc-a");
        spikeA.setCityId("hyd-in");
        spikeA.setCategory(IssueCategory.BLOCKED_DRAINAGE);
        spikeA.setLocation(new GeoJsonPoint(78.4867, 17.3850));
        spikeA.setCreatedAt(now.minus(1, ChronoUnit.DAYS));

        Incident spikeB = new Incident();
        spikeB.setId("inc-b");
        spikeB.setCityId("hyd-in");
        spikeB.setCategory(IssueCategory.BLOCKED_DRAINAGE);
        spikeB.setLocation(new GeoJsonPoint(78.4868, 17.3851));
        spikeB.setCreatedAt(now.minus(2, ChronoUnit.DAYS));

        when(incRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(singleton, spikeA, spikeB));

        UserPrincipal hydReviewer = principal("r-1", "rev@hyd.test", Role.REVIEWER, "hyd-in");
        Map<String, Object> overview = service.getIntelligenceOverview("hyd-in", null, null, null, null, null, hydReviewer);
        List<Map<String, Object>> emerging = (List<Map<String, Object>>) overview.get("emergingSignals");
        assertThat(emerging).isNotEmpty();
        assertThat(emerging.get(0).get("patternLabel")).isEqualTo("POTENTIAL_PATTERN_NOT_CONFIRMED_EMERGENCY");

        Map<String, Object> publicHotspots = service.getHotspots("hyd-in", null, null, null, null, true, null);
        List<Map<String, Object>> cells = (List<Map<String, Object>>) publicHotspots.get("heatmapCells");
        assertThat(cells).hasSize(1);
        assertThat(cells.get(0).get("densityCount")).isEqualTo(2);
    }

    @Test
    @SuppressWarnings("unchecked")
    void enforcesCityIsolationAndSupportsModelRollbackWithHumanAuthorityDecisionSupport() {
        IncidentRepository incRepo = mock(IncidentRepository.class);
        EvidenceRepository evRepo = mock(EvidenceRepository.class);
        AIAnalysisRepository aiRepo = mock(AIAnalysisRepository.class);
        DuplicateSuggestionRepository sugRepo = mock(DuplicateSuggestionRepository.class);
        AuditLogService auditService = mock(AuditLogService.class);
        AppProperties props = new AppProperties();

        Incident blrInc = new Incident();
        blrInc.setId("inc-blr");
        blrInc.setIncidentCode("BLR-INC-1");
        blrInc.setCityId("blr-in");
        blrInc.setCategory(IssueCategory.WATER_LEAKAGE);
        blrInc.setStatus(IncidentStatus.SUBMITTED);
        blrInc.setLocation(new GeoJsonPoint(77.5946, 12.9716));
        when(incRepo.findById("inc-blr")).thenReturn(Optional.of(blrInc));

        PredictiveDecisionSupportService pds = new PredictiveDecisionSupportService(
                incRepo, mock(ReportRepository.class), evRepo, aiRepo, sugRepo,
                mock(CityRepository.class), new CityAccessValidator(), auditService, props);

        UserPrincipal hydAdmin = principal("a-1", "admin@hyd.test", Role.CITY_ADMIN, "hyd-in");
        assertThatThrownBy(() -> pds.getDecisionSupport("inc-blr", hydAdmin))
                .isInstanceOf(AccessDeniedException.class);

        UserPrincipal blrReviewer = principal("r-blr", "rev@blr.test", Role.REVIEWER, "blr-in");
        when(incRepo.findNearby(any(), org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.anyDouble())).thenReturn(List.of(blrInc));
        when(evRepo.findByIncidentIdOrderByUploadedAtDesc("inc-blr")).thenReturn(List.of());
        when(aiRepo.findByIncidentIdOrderByCreatedAtDesc("inc-blr")).thenReturn(List.of());
        when(sugRepo.findByTargetIncidentIdAndStatusOrderBySimilarityScoreDesc(any(), any())).thenReturn(List.of());

        Map<String, Object> ds = pds.getDecisionSupport("inc-blr", blrReviewer);
        assertThat(ds.get("humanAuthorityRequired")).isEqualTo(true);
        assertThat((List<Map<String, Object>>) ds.get("suggestedNextActions")).isNotEmpty();

        Map<String, Object> rolledBack = pds.updateOrRollbackModelVersion("placeholder", "Drift check rollback", hydAdmin);
        assertThat(rolledBack.get("activeModelVersion")).isEqualTo("placeholder");
        assertThat(rolledBack.get("provider")).isEqualTo("placeholder");
    }
}
