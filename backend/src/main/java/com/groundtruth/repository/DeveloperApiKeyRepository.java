package com.groundtruth.repository;

import com.groundtruth.model.DeveloperApiKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeveloperApiKeyRepository extends JpaRepository<DeveloperApiKey, String> {
    List<DeveloperApiKey> findByCityIdOrderByCreatedAtDesc(String cityId);
}
