package com.groundtruth.repository;

import com.groundtruth.model.VolunteerObservationTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VolunteerTaskRepository extends JpaRepository<VolunteerObservationTask, String> {
    List<VolunteerObservationTask> findByCityIdOrderByCreatedAtDesc(String cityId);
}
