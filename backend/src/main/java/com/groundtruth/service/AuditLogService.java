package com.groundtruth.service;

import com.groundtruth.model.AuditLog;
import com.groundtruth.repository.AuditLogRepository;
import com.groundtruth.security.UserPrincipal;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public AuditLog record(String cityId,
                           UserPrincipal actor,
                           String action,
                           String targetType,
                           String targetId,
                           Map<String, Object> metadata) {
        AuditLog entry = new AuditLog();
        entry.setCityId(cityId);
        if (actor != null) {
            entry.setActorId(actor.getId());
            entry.setActorEmail(actor.getEmail());
            entry.setActorRole(actor.getRole().name());
        } else {
            entry.setActorId("SYSTEM");
            entry.setActorEmail("system@groundtruth.local");
            entry.setActorRole("SYSTEM");
        }
        entry.setAction(action);
        entry.setTargetType(targetType);
        entry.setTargetId(targetId);
        if (metadata != null) {
            entry.setMetadata(metadata);
        }
        return auditLogRepository.save(entry);
    }
}
