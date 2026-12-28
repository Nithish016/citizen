package com.groundtruth.repository;

import com.groundtruth.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, String> {
    List<AuditLog> findByTargetIdOrderByCreatedAtDesc(String targetId);
    List<AuditLog> findByCityIdOrderByCreatedAtDesc(String cityId);
}
