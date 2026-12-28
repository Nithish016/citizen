package com.groundtruth.repository;

import com.groundtruth.model.IncidentReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IncidentReviewRepository extends JpaRepository<IncidentReview, String> {
    List<IncidentReview> findByIncidentIdOrderByCreatedAtDesc(String incidentId);
    List<IncidentReview> findByCityIdOrderByCreatedAtDesc(String cityId);
}
