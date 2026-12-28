package com.groundtruth.repository;

import com.groundtruth.model.PilotCampaign;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PilotCampaignRepository extends JpaRepository<PilotCampaign, String> {
    List<PilotCampaign> findByCityIdOrderByCreatedAtDesc(String cityId);
}
