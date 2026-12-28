package com.groundtruth.integration;

import com.groundtruth.model.Incident;

import java.util.Optional;

/**
 * Contract for future authorized municipal grievance system integrations.
 * Implementations must remain disabled until official credentials,
 * API specifications, and authorization agreements are provisioned.
 */
public interface MunicipalGrievanceGateway {
    String systemName();
    boolean isAuthorized();
    Optional<String> forwardVerifiedIncident(Incident incident);
}
