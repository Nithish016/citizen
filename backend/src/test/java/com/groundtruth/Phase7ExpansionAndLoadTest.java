package com.groundtruth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.groundtruth.config.AppProperties;
import com.groundtruth.config.CityBootstrapRunner;
import com.groundtruth.exception.AiProviderUnavailableException;
import com.groundtruth.integration.UnconfiguredMunicipalIntegrations;
import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.AIAnalysisStatus;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.AuditLog;
import com.groundtruth.model.City;
import com.groundtruth.model.CommunityFeedback;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Notification;
import com.groundtruth.model.PrivacyRequest;
import com.groundtruth.model.Role;
import com.groundtruth.model.SeverityLevel;
import com.groundtruth.model.User;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.AuditLogRepository;
import com.groundtruth.repository.CityRepository;
import com.groundtruth.repository.CommunityFeedbackRepository;
import com.groundtruth.repository.DuplicateSuggestionRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentReviewRepository;
import com.groundtruth.repository.IncidentUpdateRepository;
import com.groundtruth.repository.NotificationRepository;
import com.groundtruth.repository.PrivacyRequestRepository;
import com.groundtruth.repository.UserRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.AIUsagePolicyService;
import com.groundtruth.service.AuditLogService;
import com.groundtruth.service.AuthorityReviewService;
import com.groundtruth.service.GeocodingService;
import com.groundtruth.service.NotificationService;
import com.groundtruth.service.PriorityScoringService;
import com.groundtruth.service.StorageService;
import com.groundtruth.controller.TransparencyController;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.groundtruth.model.GeoJsonPoint;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class Phase7ExpansionAndLoadTest {

    @Test
    void multiCityDefaultsCoverSixIndianMetrosWithBoundsAndLanguages() {
        List<City> cities = CityBootstrapRunner.buildDefaultIndianCities();
        assertEquals(6, cities.size());
        assertTrue(cities.stream().anyMatch(c -> "hyd-in".equals(c.getCityId()) && c.isPilotActive()));
        assertTrue(cities.stream().anyMatch(c -> "blr-in".equals(c.getCityId()) && c.getSupportedLanguages().contains("kn")));
        assertTrue(cities.stream().anyMatch(c -> "che-in".equals(c.getCityId()) && c.getSupportedLanguages().contains("ta")));
        assertTrue(cities.stream().anyMatch(c -> "mum-in".equals(c.getCityId()) && c.getSupportedLanguages().contains("mr")));
        assertTrue(cities.stream().anyMatch(c -> "del-in".equals(c.getCityId())));
        assertTrue(cities.stream().anyMatch(c -> "pun-in".equals(c.getCityId())));
        cities.forEach(c -> {
            assertEquals(4, c.getBoundingBox().size());
            assertTrue(c.getRetentionDays() >= 365);
        });
    }

    @Test
    void strictCityIsolationBlocksCrossCityAdminAndReviewer() {
        CityAccessValidator validator = new CityAccessValidator();

        User blrAdmin = new User();
        blrAdmin.setId("u-blr-admin");
        blrAdmin.setEmail("blr.admin@groundtruth.test");
        blrAdmin.setRole(Role.CITY_ADMIN);
        blrAdmin.setCityId("blr-in");
        blrAdmin.setActive(true);
        UserPrincipal blrPrincipal = new UserPrincipal(blrAdmin);

        assertEquals("blr-in", validator.resolveEffectiveCityId(blrPrincipal, "blr-in"));
        assertThrows(AccessDeniedException.class, () -> validator.resolveEffectiveCityId(blrPrincipal, "hyd-in"));
        assertThrows(AccessDeniedException.class, () -> validator.assertCanAccessCity(blrPrincipal, "che-in"));

        User platformAdmin = new User();
        platformAdmin.setId("u-plat-admin");
        platformAdmin.setEmail("platform@groundtruth.test");
        platformAdmin.setRole(Role.PLATFORM_ADMIN);
        platformAdmin.setCityId("hyd-in");
        platformAdmin.setActive(true);
        UserPrincipal platformPrincipal = new UserPrincipal(platformAdmin);

        assertEquals("mum-in", validator.resolveEffectiveCityId(platformPrincipal, "mum-in"));
        assertDoesNotThrow(() -> validator.assertCanAccessCity(platformPrincipal, "del-in"));
    }

    @Test
    void notificationsLocalizeAcrossEightIndianLanguages() {
        NotificationRepository notifRepo = mock(NotificationRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        when(notifRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        NotificationService service = new NotificationService(notifRepo, userRepo);

        Map<String, String> expectedPrefixes = Map.of(
                "en", "Report Submitted",
                "te", "ఫిర్యాదు సమర్పించబడింది",
                "hi", "रिपोर्ट दर्ज की गई",
                "ta", "புகார் சமர்ப்பிக்கப்பட்டது",
                "kn", "ವರದಿ ಸಲ್ಲಿಸಲಾಗಿದೆ",
                "mr", "तक्रार नोंदवली गेली",
                "bn", "রিপোর্ট জমা হয়েছে",
                "ml", "റിപ്പോർട്ട് സമർപ്പിച്ചു"
        );

        expectedPrefixes.forEach((lang, prefix) -> {
            User u = new User();
            u.setId("user-" + lang);
            u.setPreferredLanguage(lang);
            when(userRepo.findById("user-" + lang)).thenReturn(Optional.of(u));

            service.notifyUser("hyd-in", "user-" + lang, "Report Submitted: #HYD-01", "Received", "inc-1", "rpt-1");
            ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
            verify(notifRepo, atLeastOnce()).save(captor.capture());
            Notification saved = captor.getValue();
            assertTrue(saved.getTitle().startsWith(prefix), "Expected prefix for " + lang);
        });
    }

    @Test
    void aiUsageQuotaAndUnconfiguredIntegrationAndTransparencyWorkflowWork() {
        AppProperties props = new AppProperties();
        props.getAi().setDailyLimitPerCity(2);
        props.getAi().setEstimatedCostPerCallUsd(0.002);
        AIUsagePolicyService usagePolicy = new AIUsagePolicyService(props);

        usagePolicy.checkAndConsumeQuota("hyd-in");
        usagePolicy.checkAndConsumeQuota("hyd-in");
        assertEquals(2, usagePolicy.getTodayUsageCount("hyd-in"));
        assertThrows(AiProviderUnavailableException.class, () -> usagePolicy.checkAndConsumeQuota("hyd-in"));
        assertDoesNotThrow(() -> usagePolicy.checkAndConsumeQuota("blr-in"));

        UnconfiguredMunicipalIntegrations integrations = new UnconfiguredMunicipalIntegrations();
        assertFalse(integrations.isAuthorized());
        assertTrue(integrations.forwardVerifiedIncident(new Incident()).isEmpty());

        CityRepository cityRepo = mock(CityRepository.class);
        GeocodingService geocodingService = new GeocodingService(props, cityRepo, new ObjectMapper());
        assertThrows(AiProviderUnavailableException.class, () -> geocodingService.searchLocation("Madhapur", "hyd-in"));

        IncidentRepository incidentRepo = mock(IncidentRepository.class);
        CommunityFeedbackRepository fbRepo = mock(CommunityFeedbackRepository.class);
        PrivacyRequestRepository privRepo = mock(PrivacyRequestRepository.class);
        AuditLogService auditLogService = mock(AuditLogService.class);

        City hyd = CityBootstrapRunner.buildDefaultIndianCities().get(0);
        Incident inc = new Incident();
        inc.setId("inc-hyd-1");
        inc.setCityId("hyd-in");
        inc.setStatus(IncidentStatus.RESOLVED);
        inc.setVerified(true);
        inc.setCategory(IssueCategory.POTHOLE_ROAD);
        when(cityRepo.findByCityId("hyd-in")).thenReturn(Optional.of(hyd));
        when(incidentRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(inc));
        when(incidentRepo.findById("inc-hyd-1")).thenReturn(Optional.of(inc));
        when(fbRepo.save(any())).thenAnswer(inv -> {
            CommunityFeedback f = inv.getArgument(0);
            f.setId("fb-1");
            return f;
        });
        when(privRepo.save(any())).thenAnswer(inv -> {
            PrivacyRequest r = inv.getArgument(0);
            r.setId("priv-1");
            return r;
        });

        TransparencyController controller = new TransparencyController(
                cityRepo, incidentRepo, fbRepo, privRepo, auditLogService, integrations);

        ResponseEntity<Map<String, Object>> statsResp = controller.getPublicCityStats("hyd-in");
        assertEquals(200, statsResp.getStatusCode().value());
        assertEquals(false, statsResp.getBody().get("officialMunicipalIntegrationActive"));
        assertEquals(1L, statsResp.getBody().get("resolvedIncidents"));

        ResponseEntity<Map<String, Object>> fbResp = controller.submitIncidentFeedback(
                "inc-hyd-1",
                Map.of("rating", 5, "resolvedToSatisfaction", true, "comment", "Road patched cleanly"),
                null
        );
        assertEquals(5, fbResp.getBody().get("rating"));

        User citizen = new User();
        citizen.setId("cit-1");
        citizen.setEmail("cit@groundtruth.test");
        citizen.setCityId("hyd-in");
        citizen.setRole(Role.CITIZEN);
        citizen.setActive(true);

        ResponseEntity<PrivacyRequest> privResp = controller.submitPrivacyRequest(
                Map.of("requestType", "CORRECTION", "targetRecordId", "rpt-1", "details", "Update ward label"),
                new UserPrincipal(citizen)
        );
        assertEquals("CORRECTION", privResp.getBody().getRequestType());
    }

    @Test
    void scalabilityLoadBenchmarkAcrossIndianCitiesAndConcurrentWorkload() throws Exception {
        AppProperties props = new AppProperties();
        PriorityScoringService scoringService = new PriorityScoringService(props);
        List<City> cities = CityBootstrapRunner.buildDefaultIndianCities();
        NotificationRepository notifRepo = mock(NotificationRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        when(notifRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(userRepo.findById(any())).thenReturn(Optional.empty());
        NotificationService notifService = new NotificationService(notifRepo, userRepo);

        final int totalOperations = 2400; // 400 per city across 6 Indian cities
        final int threads = 8;
        List<Double> latenciesMs = Collections.synchronizedList(new ArrayList<>(totalOperations));

        Runtime runtime = Runtime.getRuntime();
        System.gc();
        long memBefore = runtime.totalMemory() - runtime.freeMemory();
        long suiteStartNs = System.nanoTime();

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Callable<Void>> tasks = new ArrayList<>(threads);
        int perThread = totalOperations / threads;

        for (int t = 0; t < threads; t++) {
            final int workerIdx = t;
            tasks.add(() -> {
                for (int i = 0; i < perThread; i++) {
                    long opStart = System.nanoTime();
                    int globalIdx = workerIdx * perThread + i;
                    City city = cities.get(globalIdx % cities.size());

                    Incident inc = new Incident();
                    inc.setId("load-inc-" + globalIdx);
                    inc.setIncidentCode(city.getIncidentPrefix() + "-INC-" + globalIdx);
                    inc.setCityId(city.getCityId());
                    inc.setCategory(IssueCategory.values()[globalIdx % IssueCategory.values().length]);
                    inc.setReportCount(1 + (globalIdx % 5));
                    inc.setLocation(new GeoJsonPoint(
                            city.getCenter().getX() + ((globalIdx % 10) * 0.001),
                            city.getCenter().getY() + ((globalIdx % 10) * 0.001)
                    ));
                    inc.setCreatedAt(Instant.now());

                    AIAnalysis ai = new AIAnalysis();
                    ai.setStatus(AIAnalysisStatus.COMPLETED);
                    ai.setCategory(AICategory.ROAD_DAMAGE);
                    ai.setSeverity(SeverityLevel.values()[globalIdx % SeverityLevel.values().length]);
                    ai.setConfidence(0.88);

                    PriorityScoringService.PriorityAssessment assessment = scoringService.calculate(inc, ai);
                    assertTrue(assessment.score() >= 0.0 && assessment.score() <= 100.0);

                    if (globalIdx % 4 == 0) {
                        notifService.notifyUser(city.getCityId(), "u-" + globalIdx,
                                "Report Submitted: " + inc.getIncidentCode(),
                                "Queued for city triage", inc.getId(), "rpt-" + globalIdx);
                    }

                    long opEnd = System.nanoTime();
                    latenciesMs.add((opEnd - opStart) / 1_000_000.0);
                }
                return null;
            });
        }

        List<Future<Void>> futures = pool.invokeAll(tasks);
        for (Future<Void> f : futures) {
            f.get();
        }
        pool.shutdown();

        long suiteElapsedMs = (System.nanoTime() - suiteStartNs) / 1_000_000L;
        long memAfter = runtime.totalMemory() - runtime.freeMemory();
        double heapDeltaMb = Math.max(0.0, (memAfter - memBefore) / (1024.0 * 1024.0));

        List<Double> sorted = new ArrayList<>(latenciesMs);
        Collections.sort(sorted);
        double p50 = sorted.get((int) (sorted.size() * 0.50));
        double p95 = sorted.get((int) (sorted.size() * 0.95));
        double throughputOpsPerSec = totalOperations / Math.max(0.001, suiteElapsedMs / 1000.0);

        System.out.printf(
                "[LOAD-TEST-METRICS] cities=%d threads=%d operations=%d elapsedMs=%d throughput=%.1f ops/sec p50=%.3fms p95=%.3fms heapDeltaMb=%.2f%n",
                cities.size(), threads, totalOperations, suiteElapsedMs, throughputOpsPerSec, p50, p95, heapDeltaMb
        );

        assertEquals(totalOperations, sorted.size());
        assertTrue(suiteElapsedMs < 15000, "2400 multi-city scoring+notification ops should finish well under 15s");
    }

    @Test
    void aiAnalyticsScopesRecentAuditLogsToRequestedCity() {
        AIAnalysisRepository aiRepo = mock(AIAnalysisRepository.class);
        DuplicateSuggestionRepository dupRepo = mock(DuplicateSuggestionRepository.class);
        IncidentReviewRepository revRepo = mock(IncidentReviewRepository.class);
        AuditLogRepository auditRepo = mock(AuditLogRepository.class);

        AuditLog hydLog = new AuditLog();
        hydLog.setId("log-hyd");
        hydLog.setCityId("hyd-in");
        hydLog.setAction("VERIFY");

        when(aiRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(dupRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(revRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(auditRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(hydLog));

        AuthorityReviewService service = new AuthorityReviewService(
                mock(IncidentRepository.class), revRepo, mock(IncidentUpdateRepository.class),
                aiRepo, dupRepo, mock(EvidenceRepository.class), mock(UserRepository.class),
                mock(StorageService.class), auditRepo, new AuditLogService(auditRepo),
                mock(NotificationService.class), new CityAccessValidator());

        Map<String, Object> analytics = service.getAiAnalytics("hyd-in");
        @SuppressWarnings("unchecked")
        List<AuditLog> logs = (List<AuditLog>) analytics.get("recentAuditLogs");
        assertEquals(1, logs.size());
        assertEquals("hyd-in", logs.get(0).getCityId());
        verify(auditRepo, never()).findAll();
    }
}
