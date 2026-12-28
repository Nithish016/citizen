package com.groundtruth.repository;

import com.groundtruth.model.IncidentUpdate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IncidentUpdateRepository extends JpaRepository<IncidentUpdate, String> {
    List<IncidentUpdate> findByIncidentIdOrderByCreatedAtAsc(String incidentId);
}
