package com.groundtruth;

import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.AIAnalysisStatus;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.DuplicateDecisionStatus;
import com.groundtruth.model.DuplicateSuggestion;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentReview;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Report;
import com.groundtruth.model.Role;
import com.groundtruth.model.User;
import com.groundtruth.model.Ward;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.DuplicateSuggestionRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentReviewRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.repository.WardRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.CivicIntelligenceService;
import com.groundtruth.service.PilotOperationsService;
import org.junit.jupiter.api.Test;
import com.groundtruth.model.GeoJsonPoint;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class Phase12IntelligenceTest {

    private UserPrincipal admin(String cityId) {
        User u = new User();
        u.setId("adm-" + cityId);
        u.setEmail("admin@" + cityId + ".in");
        u.setRole(Role.CITY_ADMIN);
        u.setCityId(cityId);
        u.setActive(true);
        return new UserPrincipal(u);
    }

    @Test
    void returnsInsufficientDataWhenHistoricalSampleIsTooSmallAndForecastsWhenAdequate() {
        IncidentRepository incRepo = mock(IncidentRepository.class);
        ReportRepository rptRepo = mock(ReportRepository.class);
        AIAnalysisRepository aiRepo = mock(AIAnalysisRepository.class);
        IncidentReviewRepository revRepo = mock(IncidentReviewRepository.class);
        DuplicateSuggestionRepository dupRepo = mock(DuplicateSuggestionRepository.class);
        WardRepository wardRepo = mock(WardRepository.class);
        PilotOperationsService pilotOps = mock(PilotOperationsService.class);

        CivicIntelligenceService service = new CivicIntelligenceService(
                incRepo, rptRepo, aiRepo, revRepo, dupRepo, wardRepo,
                new CityAccessValidator(), pilotOps);

        UserPrincipal hydAdmin = admin("hyd-in");

        // Insufficient data (< 10 reports or < 14 days span)
        Report smallR = new Report();
        smallR.setCreatedAt(Instant.now());
        when(rptRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(smallR));
        when(incRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());

        Map<String, Object> sparsePred = service.getPredictiveAnalytics("hyd-in", hydAdmin);
        assertEquals(CivicIntelligenceService.INSUFFICIENT_DATA, sparsePred.get("predictionStatus"));
        assertEquals(CivicIntelligenceService.INSUFFICIENT_DATA, sparsePred.get("expectedNext7DaysVolume"));

        // Adequate dataset (>= 10 reports across > 14 days)
        List<Report> adequateReports = new ArrayList<>();
        List<Incident> adequateIncidents = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            Report r = new Report();
            r.setId("r-" + i);
            r.setCityId("hyd-in");
            r.setCreatedAt(Instant.now().minus(i * 2L, ChronoUnit.DAYS));
            adequateReports.add(r);

            Incident inc = new Incident();
            inc.setId("i-" + i);
            inc.setCityId("hyd-in");
            inc.setCategory(IssueCategory.POTHOLE_ROAD);
            inc.setPriority("HIGH");
            inc.setWardId("HYD-WARD-1");
            inc.setLocation(new GeoJsonPoint(78.3901, 17.4401));
            inc.setCreatedAt(Instant.now().minus(i * 2L, ChronoUnit.DAYS));
            adequateIncidents.add(inc);
        }
        when(rptRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(adequateReports);
        when(incRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(adequateIncidents);

        Map<String, Object> richPred = service.getPredictiveAnalytics("hyd-in", hydAdmin);
        assertEquals("AVAILABLE", richPred.get("predictionStatus"));
        assertTrue(((Number) richPred.get("expectedNext7DaysVolume")).doubleValue() > 0.0);
        assertEquals("POTHOLE_ROAD", richPred.get("emergingCategoryForecast"));

        // Cross-city admin denied
        assertThrows(AccessDeniedException.class, () -> service.getPredictiveAnalytics("blr-in", hydAdmin));
    }

    @Test
    void computesHotspotsRecurringPatternsAndModelEvaluationFromRealData() {
        IncidentRepository incRepo = mock(IncidentRepository.class);
        ReportRepository rptRepo = mock(ReportRepository.class);
        AIAnalysisRepository aiRepo = mock(AIAnalysisRepository.class);
        IncidentReviewRepository revRepo = mock(IncidentReviewRepository.class);
        DuplicateSuggestionRepository dupRepo = mock(DuplicateSuggestionRepository.class);
        WardRepository wardRepo = mock(WardRepository.class);
        PilotOperationsService pilotOps = mock(PilotOperationsService.class);

        Incident i1 = new Incident();
        i1.setId("i1");
        i1.setCityId("hyd-in");
        i1.setCategory(IssueCategory.WATER_LEAKAGE);
        i1.setPriority("CRITICAL");
        i1.setWardId("W-MADHAPUR");
        i1.setLocation(new GeoJsonPoint(78.391, 17.448));
        i1.setCreatedAt(Instant.now().minus(1, ChronoUnit.DAYS));

        Incident i2 = new Incident();
        i2.setId("i2");
        i2.setCityId("hyd-in");
        i2.setCategory(IssueCategory.WATER_LEAKAGE);
        i2.setPriority("HIGH");
        i2.setWardId("W-MADHAPUR");
        i2.setLocation(new GeoJsonPoint(78.3915, 17.4482));
        i2.setCreatedAt(Instant.now().minus(2, ChronoUnit.DAYS));

        AIAnalysis a1 = new AIAnalysis();
        a1.setIncidentId("i1");
        a1.setStatus(AIAnalysisStatus.COMPLETED);
        a1.setCategory(AICategory.WATER_LEAKAGE);
        a1.setConfidence(0.92);
        a1.setLatencyMs(420);
        a1.setEstimatedCostUsd(0.002);

        IncidentReview rev = new IncidentReview();
        rev.setIncidentId("i1");
        rev.setActionType("REVIEWER_OVERRIDE");

        DuplicateSuggestion dup = new DuplicateSuggestion();
        dup.setStatus(DuplicateDecisionStatus.ACCEPTED);

        Ward w = new Ward();
        w.setId("w1");
        w.setCityId("hyd-in");

        when(incRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(i1, i2));
        when(wardRepo.findByCityId("hyd-in")).thenReturn(List.of(w));
        when(aiRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(a1));
        when(revRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(rev));
        when(dupRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(dup));

        CivicIntelligenceService service = new CivicIntelligenceService(
                incRepo, rptRepo, aiRepo, revRepo, dupRepo, wardRepo,
                new CityAccessValidator(), pilotOps);

        UserPrincipal hydAdmin = admin("hyd-in");

        Map<String, Object> overview = service.getIntelligenceOverview("hyd-in", null, null, hydAdmin);
        assertEquals(2, overview.get("totalIncidents"));
        assertEquals(1, overview.get("recurringZonesCount"));

        Map<String, Object> hotspots = service.getHotspots(
                "hyd-in", "WATER_LEAKAGE", null, null, null, true, null);
        assertEquals(true, hotspots.get("publicSafeRounded"));
        assertEquals(2, hotspots.get("matchedIncidentsCount"));

        Map<String, Object> modelEval = service.getModelEvaluation("hyd-in", hydAdmin);
        assertEquals(1L, modelEval.get("completedAnalyses"));
        assertEquals(100.0, modelEval.get("reviewerOverridePercentage"));
        assertEquals(100.0, modelEval.get("duplicateAcceptancePercentage"));
        assertEquals(420.0, modelEval.get("averageLatencyMs"));
    }
}
