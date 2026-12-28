package com.groundtruth.service;

import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.integration.BillingGateway;
import com.groundtruth.model.Incident;
import com.groundtruth.model.PartnerOrganization;
import com.groundtruth.model.Role;
import com.groundtruth.model.VolunteerObservationTask;
import com.groundtruth.model.VolunteerProfile;
import com.groundtruth.repository.IncidentCommentRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.PartnerOrganizationRepository;
import com.groundtruth.repository.VolunteerProfileRepository;
import com.groundtruth.repository.VolunteerTaskRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PartnerVolunteerService {

    private static final Set<String> VALID_PARTNER_TYPES = Set.of(
            "COMMUNITY_ORG",
            "RWA",
            "NGO",
            "EDUCATIONAL_INSTITUTION",
            "AUTHORIZED_MUNICIPAL",
            "CIVIC_VOLUNTEER_GROUP"
    );

    private final PartnerOrganizationRepository partnerRepository;
    private final VolunteerProfileRepository volunteerRepository;
    private final VolunteerTaskRepository taskRepository;
    private final IncidentRepository incidentRepository;
    private final IncidentCommentRepository commentRepository;
    private final BillingGateway billingGateway;
    private final AuditLogService auditLogService;
    private final CityAccessValidator cityAccessValidator;

    public PartnerVolunteerService(PartnerOrganizationRepository partnerRepository,
                                   VolunteerProfileRepository volunteerRepository,
                                   VolunteerTaskRepository taskRepository,
                                   IncidentRepository incidentRepository,
                                   IncidentCommentRepository commentRepository,
                                   BillingGateway billingGateway,
                                   AuditLogService auditLogService,
                                   CityAccessValidator cityAccessValidator) {
        this.partnerRepository = partnerRepository;
        this.volunteerRepository = volunteerRepository;
        this.taskRepository = taskRepository;
        this.incidentRepository = incidentRepository;
        this.commentRepository = commentRepository;
        this.billingGateway = billingGateway;
        this.auditLogService = auditLogService;
        this.cityAccessValidator = cityAccessValidator;
    }

    // --- Partner Organization Module ---

    public PartnerOrganization applyForPartner(String cityId,
                                               String name,
                                               String partnerType,
                                               String description,
                                               String contactEmail,
                                               String website,
                                               UserPrincipal applicant) {
        String type = partnerType != null ? partnerType.trim().toUpperCase() : "COMMUNITY_ORG";
        if (!VALID_PARTNER_TYPES.contains(type)) {
            throw new IllegalArgumentException("Invalid partnerType: " + type);
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Organization name is required.");
        }
        String effectiveCity = (cityId != null && !cityId.isBlank()) ? cityId.trim() : applicant.getCityId();

        PartnerOrganization org = new PartnerOrganization();
        org.setCityId(effectiveCity);
        org.setName(name.trim());
        org.setPartnerType(type);
        org.setDescription(description != null ? description.trim() : "");
        org.setContactEmail(contactEmail != null ? contactEmail.trim() : applicant.getEmail());
        org.setWebsite(website != null ? website.trim() : "");
        org.setOwnerUserId(applicant.getId());
        org.setApprovalStatus("PENDING"); // Never auto-approve partners
        org.setPlanTier("COMMUNITY");
        org.setSubscriptionStatus("INACTIVE_UNCONFIGURED");
        org.getActivityHistory().add(Map.of(
                "action", "PARTNER_APPLIED",
                "timestamp", Instant.now().toString()
        ));
        return partnerRepository.save(org);
    }

    public List<Map<String, Object>> listPublicApprovedPartners(String cityId) {
        String effectiveCity = (cityId != null && !cityId.isBlank()) ? cityId.trim() : "hyd-in";
        return partnerRepository.findByCityIdAndApprovalStatusOrderByNameAsc(effectiveCity, "APPROVED").stream()
                .map(org -> Map.<String, Object>of(
                        "id", org.getId(),
                        "cityId", org.getCityId(),
                        "name", org.getName(),
                        "partnerType", org.getPartnerType(),
                        "description", org.getDescription() != null ? org.getDescription() : "",
                        "website", org.getWebsite() != null ? org.getWebsite() : "",
                        "approvedAt", org.getApprovedAt() != null ? org.getApprovedAt().toString() : ""
                ))
                .toList();
    }

    public List<PartnerOrganization> listMyOrganizations(UserPrincipal caller) {
        return partnerRepository.findByOwnerUserIdOrderByCreatedAtDesc(caller.getId());
    }

    public List<PartnerOrganization> listAdminPartners(String cityId, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        return effectiveCity == null
                ? partnerRepository.findAll()
                : partnerRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
    }

    public PartnerOrganization reviewPartner(String partnerId,
                                             String approvalStatus,
                                             List<String> permissions,
                                             String planTier,
                                             UserPrincipal reviewer) {
        PartnerOrganization org = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner organization not found: " + partnerId));
        cityAccessValidator.assertCanAccessCity(reviewer, org.getCityId());

        String status = approvalStatus != null ? approvalStatus.trim().toUpperCase() : "APPROVED";
        if (!Set.of("APPROVED", "REJECTED", "SUSPENDED").contains(status)) {
            throw new IllegalArgumentException("approvalStatus must be APPROVED, REJECTED, or SUSPENDED.");
        }

        org.setApprovalStatus(status);
        if ("APPROVED".equals(status)) {
            org.setApprovedBy(reviewer.getEmail());
            org.setApprovedAt(Instant.now());
            if (permissions == null || permissions.isEmpty()) {
                org.setPermissions(List.of("VIEW_CITY_ANALYTICS", "EXPORT_PUBLIC_REPORTS"));
            }
        }
        if (permissions != null && !permissions.isEmpty()) {
            org.setPermissions(permissions);
        }
        if (planTier != null && !planTier.isBlank()) {
            String tier = planTier.trim().toUpperCase();
            org.setPlanTier(tier);
            Map<String, Object> plan = billingGateway.describePlan(tier);
            if (plan.get("monthlyApiQuota") instanceof Number q) {
                org.setMonthlyApiQuota(q.intValue());
            }
            org.setSubscriptionStatus(billingGateway.isPaymentConfigured() ? "ACTIVE" : "INACTIVE_UNCONFIGURED");
        }
        org.getActivityHistory().add(Map.of(
                "action", "REVIEWED_" + status,
                "actor", reviewer.getEmail(),
                "timestamp", Instant.now().toString()
        ));
        PartnerOrganization saved = partnerRepository.save(org);
        auditLogService.record(org.getCityId(), reviewer, "PARTNER_REVIEWED",
                "PartnerOrganization", saved.getId(), Map.of("status", status, "tier", saved.getPlanTier()));
        return saved;
    }

    public Map<String, Object> getPartnerDashboard(String partnerId, UserPrincipal caller) {
        PartnerOrganization org = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner organization not found: " + partnerId));

        boolean isOwner = caller.getId().equals(org.getOwnerUserId());
        if (!isOwner && !caller.getRole().isAuthority()) {
            throw new AccessDeniedException("You are not authorized to access this organization dashboard.");
        }
        if (caller.getRole() != Role.PLATFORM_ADMIN && !org.getCityId().equals(caller.getCityId())) {
            throw new AccessDeniedException("Cross-city organization dashboard access denied.");
        }
        if (!"APPROVED".equals(org.getApprovalStatus())) {
            throw new AccessDeniedException("Organization dashboard is only enabled after admin approval.");
        }

        org.setCurrentApiUsage(org.getCurrentApiUsage() + 1);
        org.getActivityHistory().add(Map.of(
                "action", "DASHBOARD_VIEWED",
                "timestamp", Instant.now().toString()
        ));
        partnerRepository.save(org);

        List<Incident> incidents = incidentRepository.findByCityIdOrderByCreatedAtDesc(org.getCityId());
        Map<String, Long> categoryCounts = incidents.stream()
                .filter(i -> i.getCategory() != null)
                .collect(Collectors.groupingBy(i -> i.getCategory().name(), Collectors.counting()));
        Map<String, Long> wardCounts = incidents.stream()
                .filter(i -> i.getWardId() != null && !i.getWardId().isBlank())
                .collect(Collectors.groupingBy(Incident::getWardId, Collectors.counting()));
        long commentCount = commentRepository.findByCityIdAndModerationStatusOrderByCreatedAtDesc(org.getCityId(), "VISIBLE").size();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("organization", Map.of(
                "id", org.getId(),
                "name", org.getName(),
                "cityId", org.getCityId(),
                "partnerType", org.getPartnerType(),
                "permissions", org.getPermissions(),
                "planTier", org.getPlanTier(),
                "subscriptionStatus", org.getSubscriptionStatus(),
                "billingConfigured", billingGateway.isPaymentConfigured(),
                "monthlyApiQuota", org.getMonthlyApiQuota(),
                "currentApiUsage", org.getCurrentApiUsage()
        ));
        out.put("analytics", Map.of(
                "totalCityIncidents", incidents.size(),
                "verifiedIncidents", incidents.stream().filter(Incident::isVerified).count(),
                "byCategory", categoryCounts,
                "publicWardDistribution", wardCounts,
                "communityCommentsCount", commentCount
        ));
        out.put("activityHistory", org.getActivityHistory());
        return out;
    }

    // --- Volunteer Network Module ---

    public VolunteerProfile registerOrUpdateVolunteer(String cityId,
                                                      List<String> wardIds,
                                                      List<String> interests,
                                                      List<String> skills,
                                                      UserPrincipal caller) {
        VolunteerProfile profile = volunteerRepository.findByUserId(caller.getId())
                .orElseGet(VolunteerProfile::new);
        profile.setUserId(caller.getId());
        profile.setCityId(cityId != null && !cityId.isBlank() ? cityId.trim() : caller.getCityId());
        if (profile.getAlias() == null || profile.getAlias().isBlank()) {
            String suffix = caller.getId().length() >= 4 ? caller.getId().substring(caller.getId().length() - 4) : caller.getId();
            profile.setAlias("Volunteer #" + suffix);
        }
        if (wardIds != null) profile.setPreferredWardIds(wardIds);
        if (interests != null) profile.setInterests(interests);
        if (skills != null) profile.setSkills(skills);
        profile.getActivityHistory().add(Map.of(
                "action", "PROFILE_UPDATED",
                "timestamp", Instant.now().toString()
        ));
        return volunteerRepository.save(profile);
    }

    public VolunteerProfile getMyVolunteerProfile(UserPrincipal caller) {
        return volunteerRepository.findByUserId(caller.getId()).orElse(null);
    }

    public List<VolunteerObservationTask> listVolunteerTasks(String cityId, UserPrincipal caller) {
        String effectiveCity = (cityId != null && !cityId.isBlank()) ? cityId.trim() : caller.getCityId();
        return taskRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
    }

    public VolunteerObservationTask claimTask(String taskId, UserPrincipal caller) {
        VolunteerProfile vol = requireActiveVolunteer(caller);
        VolunteerObservationTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer task not found: " + taskId));
        if (!"OPEN".equals(task.getStatus())) {
            throw new IllegalArgumentException("Task is no longer open.");
        }
        task.setAssignedVolunteerId(vol.getId());
        task.setStatus("CLAIMED");
        vol.getActivityHistory().add(Map.of("action", "CLAIMED_TASK", "taskId", taskId, "timestamp", Instant.now().toString()));
        volunteerRepository.save(vol);
        return taskRepository.save(task);
    }

    public VolunteerObservationTask completeTask(String taskId, String observationNote, UserPrincipal caller) {
        VolunteerProfile vol = requireActiveVolunteer(caller);
        VolunteerObservationTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer task not found: " + taskId));
        if (!vol.getId().equals(task.getAssignedVolunteerId())) {
            throw new AccessDeniedException("Task is not assigned to your volunteer profile.");
        }
        task.setObservationNote(observationNote != null ? observationNote.trim() : "");
        task.setStatus("COMPLETED");
        vol.setContributionsCount(vol.getContributionsCount() + 1);
        vol.getActivityHistory().add(Map.of("action", "COMPLETED_TASK", "taskId", taskId, "timestamp", Instant.now().toString()));
        volunteerRepository.save(vol);
        return taskRepository.save(task);
    }

    public VolunteerProfile reportVolunteerMisconduct(String volunteerId, String reason, UserPrincipal caller) {
        VolunteerProfile vol = volunteerRepository.findById(volunteerId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer profile not found: " + volunteerId));
        vol.setMisconductReportCount(vol.getMisconductReportCount() + 1);
        vol.getActivityHistory().add(Map.of("action", "MISCONDUCT_REPORTED", "timestamp", Instant.now().toString()));
        auditLogService.record(vol.getCityId(), caller, "VOLUNTEER_MISCONDUCT_REPORTED",
                "VolunteerProfile", vol.getId(), Map.of("reason", reason != null ? reason : "unspecified"));
        return volunteerRepository.save(vol);
    }

    public VolunteerObservationTask createAdminTask(String cityId, String wardId, String incidentId, String title, String description, UserPrincipal admin) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(admin, cityId);
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Task title is required.");
        }
        VolunteerObservationTask task = new VolunteerObservationTask();
        task.setCityId(effectiveCity != null ? effectiveCity : "hyd-in");
        task.setWardId(wardId);
        task.setIncidentId(incidentId);
        task.setTitle(title.trim());
        task.setDescription(description != null ? description.trim() : "");
        task.setStatus("OPEN");
        VolunteerObservationTask saved = taskRepository.save(task);
        auditLogService.record(saved.getCityId(), admin, "VOLUNTEER_TASK_CREATED", "VolunteerObservationTask", saved.getId(), Map.of("title", saved.getTitle()));
        return saved;
    }

    public List<Map<String, Object>> listAdminVolunteers(String cityId, UserPrincipal caller) {
        String effectiveCity = cityAccessValidator.resolveEffectiveCityId(caller, cityId);
        List<VolunteerProfile> list = effectiveCity == null
                ? volunteerRepository.findAll()
                : volunteerRepository.findByCityIdOrderByCreatedAtDesc(effectiveCity);
        // Strip personal user identifiers when presenting operational summaries
        return list.stream().map(v -> Map.<String, Object>of(
                "id", v.getId(),
                "alias", v.getAlias(),
                "cityId", v.getCityId(),
                "status", v.getStatus(),
                "contributionsCount", v.getContributionsCount(),
                "misconductReportCount", v.getMisconductReportCount(),
                "preferredWardIds", v.getPreferredWardIds(),
                "skills", v.getSkills()
        )).toList();
    }

    public VolunteerProfile updateVolunteerStatus(String volunteerId, String status, String reason, UserPrincipal admin) {
        VolunteerProfile vol = volunteerRepository.findById(volunteerId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer profile not found: " + volunteerId));
        cityAccessValidator.assertCanAccessCity(admin, vol.getCityId());
        String next = status != null ? status.trim().toUpperCase() : "SUSPENDED";
        if (!Set.of("ACTIVE", "SUSPENDED").contains(next)) {
            throw new IllegalArgumentException("status must be ACTIVE or SUSPENDED.");
        }
        vol.setStatus(next);
        vol.setSuspensionReason(reason);
        VolunteerProfile saved = volunteerRepository.save(vol);
        auditLogService.record(vol.getCityId(), admin, "VOLUNTEER_STATUS_UPDATED",
                "VolunteerProfile", vol.getId(), Map.of("status", next));
        return saved;
    }

    private VolunteerProfile requireActiveVolunteer(UserPrincipal caller) {
        VolunteerProfile vol = volunteerRepository.findByUserId(caller.getId())
                .orElseThrow(() -> new IllegalArgumentException("Register as a civic volunteer before claiming observation tasks."));
        if ("SUSPENDED".equalsIgnoreCase(vol.getStatus())) {
            throw new AccessDeniedException("Volunteer account is currently suspended.");
        }
        return vol;
    }
}
