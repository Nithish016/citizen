package com.groundtruth;

import com.groundtruth.model.GeoJsonPoint;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Report;
import com.groundtruth.model.Role;
import com.groundtruth.model.User;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class SupabaseJpaRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private IncidentRepository incidentRepository;

    @Autowired
    private ReportRepository reportRepository;

    @Test
    void persistsJsonbFieldsUniqueEmailsAndGeospatialNearbyQueries() {
        User user = new User();
        user.setFullName("Aarav Reddy");
        user.setEmail("aarav.jpa@groundtruth.test");
        user.setPasswordHash("hashed");
        user.setCityId("hyd-in");
        user.setRole(Role.CITIZEN);
        User savedUser = userRepository.saveAndFlush(user);
        assertNotNull(savedUser.getId());
        assertNotNull(savedUser.getCreatedAt());

        User duplicate = new User();
        duplicate.setFullName("Dup");
        duplicate.setEmail("aarav.jpa@groundtruth.test");
        duplicate.setPasswordHash("hashed");
        assertThrows(DataIntegrityViolationException.class, () -> userRepository.saveAndFlush(duplicate));

        Incident nearIncident = new Incident();
        nearIncident.setIncidentCode("HYD-JPA-001");
        nearIncident.setCityId("hyd-in");
        nearIncident.setCategory(IssueCategory.POTHOLE_ROAD);
        nearIncident.setStatus(IncidentStatus.SUBMITTED);
        nearIncident.setTitle("Banjarahills road crater");
        nearIncident.setLocation(new GeoJsonPoint(78.4480, 17.4150));
        nearIncident.setPriorityBreakdown(Map.of("severity", 80.0));
        nearIncident.setReportIds(List.of("rep-1"));
        incidentRepository.saveAndFlush(nearIncident);

        Incident farIncident = new Incident();
        farIncident.setIncidentCode("HYD-JPA-002");
        farIncident.setCityId("hyd-in");
        farIncident.setCategory(IssueCategory.GARBAGE);
        farIncident.setStatus(IncidentStatus.SUBMITTED);
        farIncident.setTitle("Far point");
        farIncident.setLocation(new GeoJsonPoint(78.6000, 17.5500));
        incidentRepository.saveAndFlush(farIncident);

        List<Incident> nearby = incidentRepository.findNearby("hyd-in", 17.4152, 78.4482, 500.0);
        assertEquals(1, nearby.size());
        assertEquals("HYD-JPA-001", nearby.get(0).getIncidentCode());
        assertEquals(List.of("rep-1"), nearby.get(0).getReportIds());
        assertEquals(List.of(78.4480, 17.4150), nearby.get(0).getLocation().getCoordinates());

        Report report = new Report();
        report.setReferenceCode("REP-JPA-001");
        report.setCityId("hyd-in");
        report.setReporterId(savedUser.getId());
        report.setCategory(IssueCategory.POTHOLE_ROAD);
        report.setLocation(new GeoJsonPoint(78.4481, 17.4151));
        reportRepository.saveAndFlush(report);
        assertEquals(1, reportRepository.findNearby("hyd-in", 17.4152, 78.4482, 500.0).size());
    }
}
