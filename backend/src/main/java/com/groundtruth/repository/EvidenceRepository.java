package com.groundtruth.repository;

import com.groundtruth.model.Evidence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EvidenceRepository extends JpaRepository<Evidence, String> {
    List<Evidence> findByIncidentIdOrderByUploadedAtDesc(String incidentId);
    List<Evidence> findByReportIdOrderByUploadedAtDesc(String reportId);
    List<Evidence> findByCityId(String cityId);
}
