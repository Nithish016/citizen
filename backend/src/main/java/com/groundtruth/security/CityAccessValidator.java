package com.groundtruth.security;

import com.groundtruth.model.Role;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
public class CityAccessValidator {

    public String resolveEffectiveCityId(UserPrincipal principal, String requestedCityId) {
        if (principal == null) {
            return requestedCityId;
        }
        if (principal.getRole() == Role.PLATFORM_ADMIN) {
            return (requestedCityId != null && !requestedCityId.isBlank()) ? requestedCityId.trim() : null;
        }
        String assignedCity = principal.getCityId();
        if (requestedCityId != null && !requestedCityId.isBlank()
                && assignedCity != null && !assignedCity.equals(requestedCityId.trim())) {
            throw new AccessDeniedException(
                    "Access denied: your account is scoped to city '" + assignedCity + "'."
            );
        }
        return assignedCity;
    }

    public void assertCanAccessCity(UserPrincipal principal, String targetCityId) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }
        if (principal.getRole() == Role.PLATFORM_ADMIN) {
            return;
        }
        if (targetCityId == null || !targetCityId.equals(principal.getCityId())) {
            throw new AccessDeniedException(
                    "Cross-city access denied for city '" + targetCityId + "'."
            );
        }
    }
}
