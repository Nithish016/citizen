package com.groundtruth.controller;

import com.groundtruth.dto.ApiResponse;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.MultiCityExpansionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/expansion")
@PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
public class ExpansionReadinessController {

    private final MultiCityExpansionService expansionService;

    public ExpansionReadinessController(MultiCityExpansionService expansionService) {
        this.expansionService = expansionService;
    }

    @GetMapping("/readiness")
    public ApiResponse<Map<String, Object>> readiness(@AuthenticationPrincipal UserPrincipal caller) {
        return ApiResponse.ok(expansionService.getExpansionReadiness(caller));
    }
}
