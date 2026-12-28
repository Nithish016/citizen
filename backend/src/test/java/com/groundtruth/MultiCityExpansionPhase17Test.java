package com.groundtruth;

import com.groundtruth.config.AppProperties;
import com.groundtruth.controller.CityController;
import com.groundtruth.model.City;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Report;
import com.groundtruth.model.Role;
import com.groundtruth.model.User;
import com.groundtruth.model.Ward;
import com.groundtruth.repository.AuditLogRepository;
import com.groundtruth.repository.CityRepository;
import com.groundtruth.repository.DepartmentRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentUpdateRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.repository.UserRepository;
import com.groundtruth.repository.WardRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.AuditLogService;
import com.groundtruth.service.DuplicateDetectionService;
import com.groundtruth.service.MultiCityExpansionService;
import com.groundtruth.service.NotificationService;
import com.groundtruth.service.PriorityScoringService;
import com.groundtruth.service.ReportService;
import com.groundtruth.service.StorageService;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import com.groundtruth.model.GeoJsonPoint;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MultiCityExpansionPhase17Test {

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
    void rejectsUnsupportedOrInactiveCityInsteadOfSilentlyReassigningToHyderabad() {
        CityRepository cityRepo = mock(CityRepository.class);
        when(cityRepo.count()).thenReturn(2L);
        when(cityRepo.findByCityId("unknown-in")).thenReturn(Optional.empty());

        City inactiveCity = new City();
        inactiveCity.setCityId("blr-in");
        inactiveCity.setName("Bengaluru");
        inactiveCity.setActive(false);
        when(cityRepo.findByCityId("blr-in")).thenReturn(Optional.of(inactiveCity));

        ReportService service = new ReportService(
                mock(ReportRepository.class),
                mock(IncidentRepository.class),
                mock(EvidenceRepository.class),
                mock(IncidentUpdateRepository.class),
                cityRepo,
                mock(StorageService.class),
                mock(PriorityScoringService.class),
                mock(DuplicateDetectionService.class),
                mock(NotificationService.class),
                mock(AuditLogService.class),
                new CityAccessValidator(),
                new AppProperties()
        );

        UserPrincipal citizen = principal("c-1", "citizen@test.in", Role.CITIZEN, "hyd-in");
        MockMultipartFile photo = new MockMultipartFile("photo", "p.jpg", "image/jpeg", new byte[]{1, 2, 3});

        assertThatThrownBy(() -> service.submitReport(
                IssueCategory.POTHOLE_ROAD, "Large broken culvert near road", "Area", 26.9, 75.8, "unknown-in", photo, citizen))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not yet supported");

        assertThatThrownBy(() -> service.submitReport(
                IssueCategory.POTHOLE_ROAD, "Large broken culvert near road", "Area", 12.97, 77.59, "blr-in", photo, citizen))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not currently active");
    }

    @Test
    @SuppressWarnings("unchecked")
    void expansionReadinessEnforcesCityScopeForCityAdminAndReportsHonestMissingPrerequisites() {
        CityRepository cityRepo = mock(CityRepository.class);
        WardRepository wardRepo = mock(WardRepository.class);
        DepartmentRepository deptRepo = mock(DepartmentRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        ReportRepository reportRepo = mock(ReportRepository.class);
        IncidentRepository incidentRepo = mock(IncidentRepository.class);
        AuditLogRepository auditRepo = mock(AuditLogRepository.class);

        City hyd = new City();
        hyd.setCityId("hyd-in");
        hyd.setName("Hyderabad");
        hyd.setState("Telangana");
        hyd.setIncidentPrefix("HYD");
        hyd.setCenter(new GeoJsonPoint(78.4867, 17.3850));
        hyd.setBoundingBox(List.of(78.20, 17.20, 78.70, 17.60));
        hyd.setPilotActive(true);
        hyd.setActive(true);

        City blr = new City();
        blr.setCityId("blr-in");
        blr.setName("Bengaluru");
        blr.setState("Karnataka");
        blr.setIncidentPrefix("BLR");
        blr.setCenter(new GeoJsonPoint(77.5946, 12.9716));
        blr.setBoundingBox(List.of(77.38, 12.80, 77.80, 13.15));
        blr.setPilotActive(false);
        blr.setActive(true);

        when(cityRepo.findAll()).thenReturn(List.of(hyd, blr));
        when(wardRepo.findByCityId("hyd-in")).thenReturn(List.of(new Ward()));
        when(wardRepo.findByCityId("blr-in")).thenReturn(List.of());
        when(deptRepo.findByCityIdOrderByNameAsc("hyd-in")).thenReturn(List.of());
        when(deptRepo.findByCityIdOrderByNameAsc("blr-in")).thenReturn(List.of());
        when(userRepo.findByCityId("hyd-in")).thenReturn(List.of());
        when(userRepo.findByCityId("blr-in")).thenReturn(List.of());
        when(reportRepo.countByCityId("hyd-in")).thenReturn(0L);
        when(reportRepo.countByCityId("blr-in")).thenReturn(0L);
        when(incidentRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(incidentRepo.findByCityIdOrderByCreatedAtDesc("blr-in")).thenReturn(List.of());
        when(auditRepo.findByCityIdOrderByCreatedAtDesc("hyd-in")).thenReturn(List.of());
        when(auditRepo.findByCityIdOrderByCreatedAtDesc("blr-in")).thenReturn(List.of());

        MultiCityExpansionService service = new MultiCityExpansionService(
                cityRepo, wardRepo, deptRepo, userRepo, reportRepo, incidentRepo, auditRepo, new AppProperties());

        UserPrincipal hydCityAdmin = principal("a-1", "admin@hyd.test", Role.CITY_ADMIN, "hyd-in");
        Map<String, Object> cityScoped = service.getExpansionReadiness(hydCityAdmin);
        assertThat(cityScoped.get("scope")).isEqualTo("CITY_SCOPED:hyd-in");
        List<Map<String, Object>> scopedList = (List<Map<String, Object>>) cityScoped.get("cities");
        assertThat(scopedList).hasSize(1);
        assertThat(scopedList.get(0).get("cityId")).isEqualTo("hyd-in");

        UserPrincipal platformAdmin = principal("p-1", "platform@gt.test", Role.PLATFORM_ADMIN, "hyd-in");
        Map<String, Object> global = service.getExpansionReadiness(platformAdmin);
        assertThat(global.get("scope")).isEqualTo("GLOBAL_INDIA");
        List<Map<String, Object>> globalList = (List<Map<String, Object>>) global.get("cities");
        assertThat(globalList).hasSize(2);
        Map<String, Object> blrCard = globalList.stream().filter(c -> "blr-in".equals(c.get("cityId"))).findFirst().orElseThrow();
        assertThat(blrCard.get("readinessStatus")).isEqualTo("NOT_READY");
        assertThat((List<String>) blrCard.get("missingPrerequisites")).contains("Verified ward dataset or boundary source");
    }

    @Test
    void blocksCrossCityConfigMutationForCityAdmin() {
        CityController controller = new CityController(
                mock(CityRepository.class),
                mock(WardRepository.class),
                new CityAccessValidator(),
                mock(AuditLogService.class),
                new AppProperties(),
                mock(Environment.class)
        );
        UserPrincipal hydAdmin = principal("a-1", "admin@hyd.test", Role.CITY_ADMIN, "hyd-in");
        CityController.UpdateCityConfigRequest req = new CityController.UpdateCityConfigRequest(
                "kn", List.of("en", "kn"), "Instructions", "Source", null, null);

        assertThatThrownBy(() -> controller.updateCityConfiguration("blr-in", req, hydAdmin))
                .isInstanceOf(AccessDeniedException.class);
    }
}
