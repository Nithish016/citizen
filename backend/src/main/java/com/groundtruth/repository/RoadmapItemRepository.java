package com.groundtruth.repository;

import com.groundtruth.model.RoadmapItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoadmapItemRepository extends JpaRepository<RoadmapItem, String> {
    List<RoadmapItem> findByPublicVisibleTrueOrderByUpdatedAtDesc();
    List<RoadmapItem> findAllByOrderByUpdatedAtDesc();
}
