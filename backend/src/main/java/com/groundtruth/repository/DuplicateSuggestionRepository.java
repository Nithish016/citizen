package com.groundtruth.repository;

import com.groundtruth.model.DuplicateDecisionStatus;
import com.groundtruth.model.DuplicateSuggestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DuplicateSuggestionRepository extends JpaRepository<DuplicateSuggestion, String> {
    List<DuplicateSuggestion> findByTargetIncidentIdOrderBySimilarityScoreDesc(String targetIncidentId);
    List<DuplicateSuggestion> findByTargetIncidentIdAndStatusOrderBySimilarityScoreDesc(
            String targetIncidentId, DuplicateDecisionStatus status);
    Optional<DuplicateSuggestion> findByTargetIncidentIdAndCandidateIncidentId(
            String targetIncidentId, String candidateIncidentId);
    List<DuplicateSuggestion> findByCityIdOrderByCreatedAtDesc(String cityId);
}
