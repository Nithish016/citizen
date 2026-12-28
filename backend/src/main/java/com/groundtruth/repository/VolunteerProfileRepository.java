package com.groundtruth.repository;

import com.groundtruth.model.VolunteerProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VolunteerProfileRepository extends JpaRepository<VolunteerProfile, String> {
    Optional<VolunteerProfile> findByUserId(String userId);
    List<VolunteerProfile> findByCityIdOrderByCreatedAtDesc(String cityId);
}
