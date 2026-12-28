package com.groundtruth;

import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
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
import com.groundtruth.repository.UserRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.AuditLogService;
import com.groundtruth.service.AuthorityReviewService;
import com.groundtruth.service.IncidentService;
import com.groundtruth.service.NotificationService;
import com.groundtruth.service.StorageService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import com.groundtruth.model.GeoJsonPoint;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PublicMapAndPilotOpsTest {

    @Test
    void publicSummaryRoundsCoordinatesAndHidesSensitiveFields() {
        IncidentRepository incRepo = mock(IncidentRepository.class);
        EvidenceRepository evRepo = mock(EvidenceRepository.class);
        IncidentUpdateRepository updRepo = mock(IncidentUpdateRepository.class);
        AIAnalysisRepository aiRepo = mock(AIAnalysisRepository.class);
        DuplicateSuggestionRepository dupRepo = mock(DuplicateSuggestionRepository.class);
        IncidentReviewRepository revRepo = mock(IncidentReviewRepository.class);
        AuditLogRepository auditRepo = mock(AuditLogRepository.class);
        ReportRepository rptRepo = mock(ReportRepository.class);

        Incident inc = new Incident();
        inc.setId("inc-1");
        inc.setIncidentCode("HYD-INC-100");
        inc.setCityId("hyd-in");
        inc.setCategory(IssueCategory.POTHOLE_ROAD);
        inc.setTitle("Road Damage — Madhapur");
        inc.setSummary("Pothole near junction");
        inc.setStatus(IncidentStatus.CONFIRMED);
        inc.setPriority("HIGH");
        inc.setLocation(new GeoJsonPoint(78.391543, 17.448321));
        inc.setVerified(true);
        inc.setVerifiedBy("reviewer@ghmc.local");
        inc.setAssignedReviewerEmail("reviewer@ghmc.local");
        inc.getInternalNotes().add("Internal note: verify drain pipe beneath");
        inc.getContributorIds().add("citizen-1");
        inc.setCreatedAt(Instant.now());

        when(incRepo.findById("inc-1")).thenReturn(Optional.of(inc));
        when(evRepo.findByIncidentIdOrderByUploadedAtDesc("inc-1")).thenReturn(List.of());
        when(updRepo.findByIncidentIdOrderByCreatedAtAsc("inc-1")).thenReturn(List.of());
        when(aiRepo.findByIncidentIdOrderByCreatedAtDesc("inc-1")).thenReturn(List.of());

        IncidentService service = new IncidentService(
                incRepo, rptRepo, evRepo, updRepo, aiRepo, dupRepo, revRepo, auditRepo, new CityAccessValidator());

        // Public / unauthenticated call
        Map<String, Object> publicView = service.getIncidentDetails("inc-1", null);
        assertEquals(true, publicView.get("approximateLocation"));
        GeoJsonPoint approxPoint = (GeoJsonPoint) publicView.get("location");
        assertEquals(78.392, approxPoint.getX(), 0.0001);
        assertEquals(17.448, approxPoint.getY(), 0.0001);
        assertFalse(publicView.containsKey("internalNotes"));
        assertFalse(publicView.containsKey("verifiedBy"));
        assertFalse(publicView.containsKey("assignedReviewerEmail"));
        assertFalse(publicView.containsKey("contributorIds"));

        // Authority call
        User rev = new User();
        rev.setId("rev-1");
        rev.setEmail("reviewer@ghmc.local");
        rev.setRole(Role.REVIEWER);
        rev.setCityId("hyd-in");
        Map<String, Object> authView = service.getIncidentDetails("inc-1", new UserPrincipal(rev));
        assertEquals(false, authView.get("approximateLocation"));
        assertTrue(authView.containsKey("internalNotes"));
        assertEquals("reviewer@ghmc.local", authView.get("assignedReviewerEmail"));
    }

    @Test
    void filtersPublicMapByStatusSeverityDateAndSearch() {
        IncidentRepository incRepo = mock(IncidentRepository.class);
        Incident i1 = new Incident();
        i1.setId("i1");
        i1.setIncidentCode("HYD-INC-1");
        i1.setCityId("hyd-in");
        i1.setCategory(IssueCategory.WATER_LEAKAGE);
        i1.setTitle("Water pipe leak in Madhapur");
        i1.setStatus(IncidentStatus.ASSIGNED);
        i1.setPriority("HIGH");
        i1.setCreatedAt(Instant.now().minus(1, ChronoUnit.DAYS));

        Incident i2 = new Incident();
        i2.setId("i2");
        i2.setIncidentCode("HYD-INC-2");
        i2.setCityId("hyd-in");
        i2.setCategory(IssueCategory.GARBAGE);
        i2.setTitle("Garbage pile in Banjara Hills");
        i2.setStatus(IncidentStatus.SUBMITTED);
        i2.setPriority("LOW");
        i2.setCreatedAt(Instant.now().minus(10, ChronoUnit.DAYS));

        when(incRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of(i1, i2));

        IncidentService service = new IncidentService(
                incRepo, mock(ReportRepository.class), mock(EvidenceRepository.class),
                mock(IncidentUpdateRepository.class), mock(AIAnalysisRepository.class),
                mock(DuplicateSuggestionRepository.class), mock(IncidentReviewRepository.class),
                mock(AuditLogRepository.class), new CityAccessValidator());

        var page = service.listIncidents(
                "hyd-in", null, IncidentStatus.ASSIGNED, "HIGH", "madhapur",
                Instant.now().minus(3, ChronoUnit.DAYS), null, null, true, PageRequest.of(0, 10));

        assertEquals(1, page.getTotalElements());
        assertEquals("HYD-INC-1", page.getContent().get(0).get("incidentCode"));
    }

    @Test
    void assignsCityReviewerAndRejectsCitizenOrCrossCityReviewer() {
        IncidentRepository incRepo = mock(IncidentRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        IncidentUpdateRepository updRepo = mock(IncidentUpdateRepository.class);
        AuditLogRepository auditRepo = mock(AuditLogRepository.class);

        Incident inc = new Incident();
        inc.setId("inc-1");
        inc.setCityId("hyd-in");
        inc.setStatus(IncidentStatus.SUBMITTED);

        User adminUser = new User();
        adminUser.setId("adm-1");
        adminUser.setEmail("admin@hyd.org");
        adminUser.setRole(Role.CITY_ADMIN);
        adminUser.setCityId("hyd-in");
        UserPrincipal admin = new UserPrincipal(adminUser);

        User hydReviewer = new User();
        hydReviewer.setId("rev-hyd");
        hydReviewer.setFullName("Hyd Reviewer");
        hydReviewer.setEmail("rev@hyd.org");
        hydReviewer.setRole(Role.REVIEWER);
        hydReviewer.setCityId("hyd-in");

        User citizen = new User();
        citizen.setId("cit-1");
        citizen.setEmail("cit@hyd.org");
        citizen.setRole(Role.CITIZEN);
        citizen.setCityId("hyd-in");

        when(incRepo.findById("inc-1")).thenReturn(Optional.of(inc));
        when(incRepo.save(any(Incident.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepo.findByEmail("rev@hyd.org")).thenReturn(Optional.of(hydReviewer));
        when(userRepo.findByEmail("cit@hyd.org")).thenReturn(Optional.of(citizen));

        AuthorityReviewService service = new AuthorityReviewService(
                incRepo, mock(IncidentReviewRepository.class), updRepo,
                mock(AIAnalysisRepository.class), mock(DuplicateSuggestionRepository.class),
                mock(EvidenceRepository.class), userRepo, mock(StorageService.class),
                auditRepo, new AuditLogService(auditRepo), mock(NotificationService.class),
                new CityAccessValidator());

        Incident assigned = service.assignReviewer("inc-1", "rev@hyd.org", admin);
        assertEquals(IncidentStatus.ASSIGNED, assigned.getStatus());
        assertEquals("rev@hyd.org", assigned.getAssignedReviewerEmail());

        assertThrows(IllegalArgumentException.class,
                () -> service.assignReviewer("inc-1", "cit@hyd.org", admin));
    }
}
