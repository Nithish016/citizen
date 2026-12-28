package com.groundtruth.model;

public enum IncidentStatus {
    SUBMITTED,
    UNDER_REVIEW,
    CONFIRMED,
    ASSIGNED,
    IN_PROGRESS,
    RESOLVED,
    REJECTED,
    // Legacy aliases retained for existing persisted records
    OPEN,
    VERIFIED
}
