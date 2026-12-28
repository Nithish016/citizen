package com.groundtruth.repository;

import com.groundtruth.model.ImprovementTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ImprovementTaskRepository extends JpaRepository<ImprovementTask, String> {
    List<ImprovementTask> findByCityIdOrderByCreatedAtDesc(String cityId);
}
