package com.groundtruth.repository;

import com.groundtruth.model.IncidentSubscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IncidentSubscriptionRepository extends JpaRepository<IncidentSubscription, String> {
    Optional<IncidentSubscription> findByIncidentIdAndUserId(String incidentId, String userId);
    List<IncidentSubscription> findByIncidentId(String incidentId);
    long countByIncidentId(String incidentId);
}
