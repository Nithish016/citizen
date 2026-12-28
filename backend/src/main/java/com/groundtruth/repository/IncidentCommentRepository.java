package com.groundtruth.repository;

import com.groundtruth.model.IncidentComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IncidentCommentRepository extends JpaRepository<IncidentComment, String> {
    List<IncidentComment> findByIncidentIdOrderByCreatedAtAsc(String incidentId);
    List<IncidentComment> findByCityIdAndModerationStatusOrderByCreatedAtDesc(String cityId, String moderationStatus);
}
