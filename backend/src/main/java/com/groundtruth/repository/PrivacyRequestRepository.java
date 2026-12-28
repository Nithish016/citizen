package com.groundtruth.repository;

import com.groundtruth.model.PrivacyRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PrivacyRequestRepository extends JpaRepository<PrivacyRequest, String> {
    List<PrivacyRequest> findByUserIdOrderByCreatedAtDesc(String userId);
}
