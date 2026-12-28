package com.groundtruth.controller;

import com.groundtruth.dto.ApiResponse;
import com.groundtruth.dto.AuthDtos;
import com.groundtruth.dto.ReviewDtos;
import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.model.AuditLog;
import com.groundtruth.model.Department;
import com.groundtruth.model.Evidence;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Role;
import com.groundtruth.model.User;
import com.groundtruth.repository.AuditLogRepository;
import com.groundtruth.repository.DepartmentRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.repository.UserRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.AuditLogService;
import com.groundtruth.service.AuthorityReviewService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
public class AdminAiController {

    private final AuthorityReviewService authorityReviewService;
    private final IncidentRepository incidentRepository;
    private final ReportRepository reportRepository;
    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final CityAccessValidator cityAccessValidator;
    private final AuditLogService auditLogService;

    public AdminAiController(AuthorityReviewService authorityReviewService,
                             IncidentRepository incidentRepository,
                             ReportRepository reportRepository,
                             AuditLogRepository auditLogRepository,
                             UserRepository userRepository,
                             DepartmentRepository departmentRepository,
                             CityAccessValidator cityAccessValidator,
                             AuditLogService auditLogService) {
        this.authorityReviewService = authorityReviewService;
        this.incidentRepository = incidentRepository;
        this.reportRepository = reportRepository;
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.cityAccessValidator = cityAccessValidator;
        this.auditLogService = auditLogService;
    }

    @GetMapping("/ai/analytics")
    public ApiResponse<Map<String, Object>> aiAnalytics(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        return ApiResponse.ok(authorityReviewService.getAiAnalytics(effectiveCity));
    }

    @GetMapping("/dashboard")
    public ApiResponse<Map<String, Object>> dashboard(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        List<Incident> source = effectiveCity == null
                ? incidentRepository.findAll()
                : incidentRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
        List<Incident> active = source.stream()
                .filter(i -> i.getMergedIntoIncidentId() == null)
                .toList();

        long totalReports = effectiveCity == null
                ? reportRepository.count()
                : reportRepository.countByCityId(effectiveCity);
        long open = active.stream().filter(i ->
                i.getStatus() == IncidentStatus.SUBMITTED || i.getStatus() == IncidentStatus.OPEN).count();
        long review = active.stream().filter(i ->
                i.getStatus() == IncidentStatus.UNDER_REVIEW || i.getStatus() == IncidentStatus.CONFIRMED
                        || i.getStatus() == IncidentStatus.ASSIGNED || i.getStatus() == IncidentStatus.IN_PROGRESS).count();
        long resolved = active.stream().filter(i -> i.getStatus() == IncidentStatus.RESOLVED).count();
        long high = active.stream().filter(i ->
                "HIGH".equalsIgnoreCase(i.getPriority()) || "CRITICAL".equalsIgnoreCase(i.getPriority())).count();

        List<Incident> priorityQueue = active.stream()
                .sorted((a, b) -> Double.compare(b.getPriorityScore(), a.getPriorityScore()))
                .limit(6)
                .toList();

        return ApiResponse.ok(Map.of(
                "cityId", effectiveCity != null ? effectiveCity : "ALL",
                "stats", Map.of(
                        "totalReports", totalReports,
                        "openIncidents", open,
                        "underReviewIncidents", review,
                        "resolvedIncidents", resolved,
                        "highPriorityIncidents", high
                ),
                "priorityQueue", priorityQueue
        ));
    }

    @GetMapping("/analytics")
    public ApiResponse<Map<String, Object>> generalAnalytics(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        List<Incident> source = effectiveCity == null
                ? incidentRepository.findAll()
                : incidentRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
        List<Incident> active = source.stream()
                .filter(i -> i.getMergedIntoIncidentId() == null)
                .toList();

        List<Map<String, Object>> byCategory = active.stream()
                .filter(i -> i.getCategory() != null)
                .collect(Collectors.groupingBy(i -> i.getCategory().name(), Collectors.counting()))
                .entrySet().stream()
                .map(e -> Map.<String, Object>of("label", e.getKey(), "count", e.getValue()))
                .toList();

        List<Map<String, Object>> byStatus = active.stream()
                .filter(i -> i.getStatus() != null)
                .collect(Collectors.groupingBy(i -> i.getStatus().name(), Collectors.counting()))
                .entrySet().stream()
                .map(e -> Map.<String, Object>of("label", e.getKey(), "count", e.getValue()))
                .toList();

        return ApiResponse.ok(Map.of("byCategory", byCategory, "byStatus", byStatus));
    }

    @PatchMapping("/incidents/{id}/status")
    public ApiResponse<Incident> updateStatus(
            @PathVariable String id,
            @RequestBody ReviewDtos.StatusUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal reviewer) {
        return ApiResponse.ok("Status updated",
                authorityReviewService.overrideReview(
                        id,
                        new ReviewDtos.ReviewerOverrideRequest(
                                null, null, null, request.status(), null, request.note(), request.internalNote()),
                        reviewer));
    }

    @PatchMapping("/incidents/{id}/assign")
    public ApiResponse<Incident> assignDepartment(
            @PathVariable String id,
            @Valid @RequestBody ReviewDtos.AssignDepartmentRequest request,
            @AuthenticationPrincipal UserPrincipal reviewer) {
        return ApiResponse.ok("Department assigned",
                authorityReviewService.overrideReview(
                        id,
                        new ReviewDtos.ReviewerOverrideRequest(
                                null, null, null, null, request.departmentId(),
                                "Assigned to department " + request.departmentId(), null),
                        reviewer));
    }

    @PatchMapping("/incidents/{id}/assign-reviewer")
    public ApiResponse<Incident> assignReviewer(
            @PathVariable String id,
            @Valid @RequestBody ReviewDtos.AssignReviewerRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ApiResponse.ok("Reviewer assigned",
                authorityReviewService.assignReviewer(id, request.reviewerIdentifier(), actor));
    }

    @PostMapping(value = "/incidents/{id}/resolution-evidence", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Evidence> uploadResolutionEvidence(
            @PathVariable String id,
            @RequestParam("photo") MultipartFile photo,
            @RequestParam(value = "note", required = false) String note,
            @AuthenticationPrincipal UserPrincipal reviewer) {
        return ApiResponse.ok("Resolution evidence uploaded",
                authorityReviewService.addResolutionEvidence(id, photo, note, reviewer));
    }

    @PostMapping("/incidents/bulk")
    public ApiResponse<Map<String, Object>> bulkUpdateIncidents(
            @Valid @RequestBody BulkIncidentRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        if (request.incidentIds() == null || request.incidentIds().isEmpty() || request.incidentIds().size() > 50) {
            throw new IllegalArgumentException("Provide between 1 and 50 incidentIds for bulk action.");
        }
        String action = request.action().trim().toUpperCase();
        String auditCity = actor.getCityId();
        for (String incId : request.incidentIds()) {
            Incident updated;
            switch (action) {
                case "UPDATE_STATUS" -> {
                    if (request.status() == null) throw new IllegalArgumentException("status is required for UPDATE_STATUS.");
                    updated = authorityReviewService.overrideReview(
                            incId,
                            new ReviewDtos.ReviewerOverrideRequest(
                                    null, null, null, request.status(), null,
                                    request.note() != null ? request.note() : "Bulk status update", null),
                            actor);
                }
                case "ASSIGN_DEPARTMENT" -> {
                    if (request.departmentId() == null || request.departmentId().isBlank()) {
                        throw new IllegalArgumentException("departmentId is required for ASSIGN_DEPARTMENT.");
                    }
                    updated = authorityReviewService.overrideReview(
                            incId,
                            new ReviewDtos.ReviewerOverrideRequest(
                                    null, null, null, null, request.departmentId().trim(),
                                    request.note() != null ? request.note() : "Bulk department assignment", null),
                            actor);
                }
                case "ASSIGN_REVIEWER" -> {
                    if (request.reviewerIdentifier() == null || request.reviewerIdentifier().isBlank()) {
                        throw new IllegalArgumentException("reviewerIdentifier is required for ASSIGN_REVIEWER.");
                    }
                    updated = authorityReviewService.assignReviewer(incId, request.reviewerIdentifier().trim(), actor);
                }
                default -> throw new IllegalArgumentException("Unsupported bulk action: " + action);
            }
            if (updated != null && updated.getCityId() != null) {
                auditCity = updated.getCityId();
            }
        }
        auditLogService.record(auditCity, actor, "BULK_INCIDENT_ACTION",
                "IncidentBatch", action,
                Map.of("action", action, "count", request.incidentIds().size(), "incidentIds", request.incidentIds()));
        return ApiResponse.ok("Bulk operation completed", Map.of(
                "action", action,
                "processedCount", request.incidentIds().size(),
                "incidentIds", request.incidentIds()
        ));
    }

    @GetMapping("/users")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Page<AuthDtos.UserProfileDto>> listUsers(
            @RequestParam(required = false) String cityId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        List<User> rawUsers = effectiveCity == null
                ? userRepository.findAll()
                : userRepository.findByCityId(effectiveCity);
        List<AuthDtos.UserProfileDto> users = rawUsers.stream()
                .map(u -> new AuthDtos.UserProfileDto(
                        u.getId(), u.getFullName(), u.getEmail(), u.getPhone(), u.getRole(), u.getCityId(), u.getPreferredLanguage()))
                .toList();
        PageRequest pr = PageRequest.of(Math.max(0, page), Math.min(Math.max(size, 1), 100));
        int start = (int) Math.min(pr.getOffset(), users.size());
        int end = Math.min(start + pr.getPageSize(), users.size());
        return ApiResponse.ok(new PageImpl<>(users.subList(start, end), pr, users.size()));
    }

    @PatchMapping("/users/{id}/role")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<AuthDtos.UserProfileDto> updateUserRole(
            @PathVariable String id,
            @Valid @RequestBody UpdateRoleRequest request,
            @AuthenticationPrincipal UserPrincipal caller) {
        User target = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
        cityAccessValidator.assertCanAccessCity(caller, target.getCityId());

        if (caller.getId().equals(target.getId())) {
            throw new AccessDeniedException("Self-role modification is prohibited.");
        }
        if (caller.getRole() == Role.CITY_ADMIN && request.role() == Role.PLATFORM_ADMIN) {
            throw new AccessDeniedException("City administrators cannot grant PLATFORM_ADMIN role.");
        }
        Role previous = target.getRole();
        target.setRole(request.role());
        User saved = userRepository.save(target);

        auditLogService.record(saved.getCityId(), caller, "USER_ROLE_UPDATED",
                "User", saved.getId(),
                Map.of("previousRole", previous.name(), "newRole", saved.getRole().name()));

        return ApiResponse.ok("User role updated", new AuthDtos.UserProfileDto(
                saved.getId(), saved.getFullName(), saved.getEmail(), saved.getPhone(), saved.getRole(), saved.getCityId(), saved.getPreferredLanguage()));
    }

    @GetMapping("/departments")
    public ApiResponse<List<Department>> listDepartments(
            @RequestParam(required = false) String cityId,
            @AuthenticationPrincipal UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        List<Department> items = effectiveCity == null
                ? departmentRepository.findAll()
                : departmentRepository.findByCityIdOrderByNameAsc(effectiveCity);
        return ApiResponse.ok(items);
    }

    @PostMapping("/departments")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Department> createDepartment(
            @Valid @RequestBody CreateDepartmentRequest request,
            @AuthenticationPrincipal UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, request.cityId());
        if (effectiveCity == null || effectiveCity.isBlank()) {
            throw new IllegalArgumentException("cityId is required.");
        }
        if (departmentRepository.findByCityIdAndCode(effectiveCity, request.code().trim().toUpperCase()).isPresent()) {
            throw new IllegalArgumentException("Department code already exists in city " + effectiveCity);
        }
        Department dept = new Department();
        dept.setCityId(effectiveCity);
        dept.setCode(request.code().trim().toUpperCase());
        dept.setName(request.name().trim());
        dept.setContactEmail(request.contactEmail());
        if (request.handledCategories() != null) {
            dept.setHandledCategories(request.handledCategories());
        }
        Department saved = departmentRepository.save(dept);
        auditLogService.record(effectiveCity, caller, "DEPARTMENT_CREATED",
                "Department", saved.getId(), Map.of("code", saved.getCode(), "name", saved.getName()));
        return ApiResponse.ok("Department created", saved);
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasAnyRole('CITY_ADMIN','PLATFORM_ADMIN')")
    public ApiResponse<Page<AuditLog>> auditLogs(
            @RequestParam(required = false) String cityId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        List<AuditLog> logs = (effectiveCity != null && !effectiveCity.isBlank())
                ? auditLogRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity)
                : auditLogRepository.findAll().stream()
                    .sorted((a, b) -> {
                        Instant t1 = a.getCreatedAt() != null ? a.getCreatedAt() : Instant.EPOCH;
                        Instant t2 = b.getCreatedAt() != null ? b.getCreatedAt() : Instant.EPOCH;
                        return t2.compareTo(t1);
                    }).toList();
        PageRequest pr = PageRequest.of(Math.max(0, page), Math.min(Math.max(size, 1), 100));
        int start = (int) Math.min(pr.getOffset(), logs.size());
        int end = Math.min(start + pr.getPageSize(), logs.size());
        return ApiResponse.ok(new PageImpl<>(logs.subList(start, end), pr, logs.size()));
    }

    public record UpdateRoleRequest(@NotNull Role role) {}

    public record BulkIncidentRequest(
            @NotNull List<String> incidentIds,
            @NotBlank String action,
            IncidentStatus status,
            String departmentId,
            String reviewerIdentifier,
            String note
    ) {}

    public record CreateDepartmentRequest(
            String cityId,
            @NotBlank String code,
            @NotBlank String name,
            String contactEmail,
            List<IssueCategory> handledCategories
    ) {}
}
