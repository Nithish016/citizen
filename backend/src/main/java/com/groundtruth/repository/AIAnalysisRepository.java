package com.groundtruth.repository;

import com.groundtruth.model.AIAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AIAnalysisRepository extends JpaRepository<AIAnalysis, String> {
    Optional<AIAnalysis> findTopByReportIdOrderByCreatedAtDesc(String reportId);
    List<AIAnalysis> findByCityIdOrderByCreatedAtDesc(String cityId);
    List<AIAnalysis> findByIncidentIdOrderByCreatedAtDesc(String incidentId);
}
