package com.groundtruth.repository;

import com.groundtruth.model.CommunityFeedback;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CommunityFeedbackRepository extends JpaRepository<CommunityFeedback, String> {
    List<CommunityFeedback> findByIncidentIdOrderByCreatedAtDesc(String incidentId);
    List<CommunityFeedback> findByCityIdOrderByCreatedAtDesc(String cityId);
    List<CommunityFeedback> findByUserIdOrderByCreatedAtDesc(String userId);
}
