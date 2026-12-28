package com.groundtruth.service;

import com.groundtruth.config.AppProperties;
import com.groundtruth.config.CityBootstrapRunner;
import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.City;
import com.groundtruth.model.Evidence;
import com.groundtruth.model.GeoJsonPoint;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentStatus;
import com.groundtruth.model.IncidentUpdate;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Report;
import com.groundtruth.repository.CityRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.IncidentUpdateRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ReportService {

    private final ReportRepository reportRepository;
    private final IncidentRepository incidentRepository;
    private final EvidenceRepository evidenceRepository;
    private final IncidentUpdateRepository updateRepository;
    private final CityRepository cityRepository;
    private final StorageService storageService;
    private final PriorityScoringService priorityScoringService;
    private final DuplicateDetectionService duplicateDetectionService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final CityAccessValidator cityAccessValidator;
    private final AppProperties appProperties;

    public ReportService(ReportRepository reportRepository,
                         IncidentRepository incidentRepository,
                         EvidenceRepository evidenceRepository,
                         IncidentUpdateRepository updateRepository,
                         CityRepository cityRepository,
                         StorageService storageService,
                         PriorityScoringService priorityScoringService,
                         DuplicateDetectionService duplicateDetectionService,
                         NotificationService notificationService,
                         AuditLogService auditLogService,
                         CityAccessValidator cityAccessValidator,
                         AppProperties appProperties) {
        this.reportRepository = reportRepository;
        this.incidentRepository = incidentRepository;
        this.evidenceRepository = evidenceRepository;
        this.updateRepository = updateRepository;
        this.cityRepository = cityRepository;
        this.storageService = storageService;
        this.priorityScoringService = priorityScoringService;
        this.duplicateDetectionService = duplicateDetectionService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
        this.cityAccessValidator = cityAccessValidator;
        this.appProperties = appProperties;
    }

    public Report submitReport(IssueCategory category,
                               String description,
                               String addressLabel,
                               double lat,
                               double lng,
                               String cityId,
                               MultipartFile photo,
                               UserPrincipal reporter) {
        if (lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw new IllegalArgumentException("Coordinates out of valid latitude/longitude bounds.");
        }
        String effectiveCity = (cityId != null && !cityId.isBlank())
                ? cityId.trim()
                : (reporter != null && reporter.getCityId() != null ? reporter.getCityId() : appProperties.getCity().getDefaultId());

        City validatedCity = resolveSupportedActiveCity(effectiveCity);
        if (validatedCity.getEnabledCategories() != null
                && !validatedCity.getEnabledCategories().isEmpty()
                && !validatedCity.getEnabledCategories().contains(category)) {
            throw new IllegalArgumentException("Category " + category + " is not enabled for city " + effectiveCity + ".");
        }

        String prefix = resolveCityPrefix(effectiveCity, validatedCity);
        StorageService.StoredFile stored = storageService.storeEvidencePhoto(photo);

        String codeSuffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String refCode = prefix + "-RPT-" + codeSuffix;
        String incCode = prefix + "-INC-" + codeSuffix;

        GeoJsonPoint point = new GeoJsonPoint(lng, lat);

        Incident incident = new Incident();
        incident.setIncidentCode(incCode);
        incident.setCityId(effectiveCity);
        incident.setCategory(category);
        incident.setAiCategory(AICategory.fromIssueCategory(category));
        incident.setTitle(buildTitle(category, addressLabel));
        incident.setSummary(description.trim());
        incident.setStatus(IncidentStatus.SUBMITTED);
        incident.setLocation(point);
        incident.setReportCount(1);
        incident.setVerified(false);
        if (reporter != null) {
            incident.getContributorIds().add(reporter.getId());
        }
        var assessment = priorityScoringService.calculate(incident, null);
        incident.setPriorityScore(assessment.score());
        incident.setPriority(assessment.recommendedLevel().name());
        incident.setPriorityBreakdown(assessment.breakdown());
        Incident savedIncident = incidentRepository.save(incident);

        Report report = new Report();
        report.setReferenceCode(refCode);
        report.setCityId(effectiveCity);
        report.setReporterId(reporter != null ? reporter.getId() : null);
        report.setReporterEmail(reporter != null ? reporter.getEmail() : null);
        report.setIncidentId(savedIncident.getId());
        report.setOriginalIncidentId(savedIncident.getId());
        report.setCategory(category);
        report.setDescription(description.trim());
        report.setAddressLabel(addressLabel);
        report.setImageContentType(stored.contentType());
        report.setLocation(point);
        report.setStatus("SUBMITTED");
        Report savedReport = reportRepository.save(report);

        Evidence evidence = new Evidence();
        evidence.setCityId(effectiveCity);
        evidence.setReportId(savedReport.getId());
        evidence.setIncidentId(savedIncident.getId());
        evidence.setUploaderId(reporter != null ? reporter.getId() : null);
        evidence.setSanitizedFilename(stored.sanitizedFilename());
        evidence.setOriginalFilename(stored.originalFilename());
        evidence.setContentType(stored.contentType());
        evidence.setSizeBytes(stored.sizeBytes());
        evidence.setSha256Hash(stored.sha256Hash());
        evidence.setCaption(description.trim());
        Evidence savedEvidence = evidenceRepository.save(evidence);

        String resolvedUrl = (stored.publicSafeUrl() != null && !stored.publicSafeUrl().isBlank())
                ? stored.publicSafeUrl()
                : "/api/v1/evidence/" + savedEvidence.getId() + "/file";
        savedEvidence.setUrl(resolvedUrl);
        savedEvidence = evidenceRepository.save(savedEvidence);

        savedReport.setImageUrl(savedEvidence.getUrl());
        savedReport.getEvidenceIds().add(savedEvidence.getId());
        savedReport = reportRepository.save(savedReport);

        savedIncident.getReportIds().add(savedReport.getId());
        incidentRepository.save(savedIncident);

        IncidentUpdate update = new IncidentUpdate();
        update.setCityId(effectiveCity);
        update.setIncidentId(savedIncident.getId());
        update.setStatus(IncidentStatus.SUBMITTED.name());
        update.setNote("Citizen report submitted (" + refCode + ")");
        update.setActorId(reporter != null ? reporter.getId() : null);
        update.setActorName("Citizen Reporter");
        updateRepository.save(update);

        duplicateDetectionService.detectForReport(savedReport);

        if (reporter != null) {
            notificationService.notifyUser(
                    effectiveCity,
                    reporter.getId(),
                    "Report Submitted: " + refCode,
                    "Your civic report has been logged and linked to incident " + incCode + ".",
                    savedIncident.getId(),
                    savedReport.getId()
            );
        }

        auditLogService.record(effectiveCity, reporter, "REPORT_SUBMITTED",
                "Report", savedReport.getId(),
                Map.of("referenceCode", refCode, "incidentId", savedIncident.getId()));

        return savedReport;
    }

    public Evidence addSupportingEvidence(String reportId,
                                          MultipartFile photo,
                                          String caption,
                                          UserPrincipal actor) {
        Report report = getReportAuthorized(reportId, actor);
        StorageService.StoredFile stored = storageService.storeEvidencePhoto(photo);

        Evidence evidence = new Evidence();
        evidence.setCityId(report.getCityId());
        evidence.setReportId(report.getId());
        evidence.setIncidentId(report.getIncidentId());
        evidence.setUploaderId(actor.getId());
        evidence.setSanitizedFilename(stored.sanitizedFilename());
        evidence.setOriginalFilename(stored.originalFilename());
        evidence.setContentType(stored.contentType());
        evidence.setSizeBytes(stored.sizeBytes());
        evidence.setSha256Hash(stored.sha256Hash());
        evidence.setCaption(caption != null && !caption.isBlank() ? caption.trim() : "Supporting evidence");
        evidence.setEvidenceType(actor.getRole().isAuthority() ? "AUTHORITY_EVIDENCE" : "SUPPORTING_PHOTO");
        Evidence saved = evidenceRepository.save(evidence);
        String resolvedUrl = (stored.publicSafeUrl() != null && !stored.publicSafeUrl().isBlank())
                ? stored.publicSafeUrl()
                : "/api/v1/evidence/" + saved.getId() + "/file";
        saved.setUrl(resolvedUrl);
        saved = evidenceRepository.save(saved);

        report.getEvidenceIds().add(saved.getId());
        reportRepository.save(report);

        auditLogService.record(report.getCityId(), actor, "SUPPORTING_EVIDENCE_ADDED",
                "Report", report.getId(), Map.of("evidenceId", saved.getId()));
        return saved;
    }

    public Page<Report> getMyReports(String reporterId, String statusFilter, Pageable pageable) {
        List<Report> all = reportRepository.findByReporterIdOrderByCreatedAtDesc(reporterId).stream()
                .filter(r -> statusFilter == null || statusFilter.isBlank()
                        || statusFilter.equalsIgnoreCase(r.getStatus()))
                .toList();
        int start = (int) Math.min(pageable.getOffset(), all.size());
        int end = Math.min(start + pageable.getPageSize(), all.size());
        return new PageImpl<>(all.subList(start, end), pageable, all.size());
    }

    public Report getReportAuthorized(String id, UserPrincipal caller) {
        Report report = reportRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + id));
        if (caller == null) {
            throw new AccessDeniedException("Authentication required.");
        }
        if (caller.getRole().isAuthority()) {
            cityAccessValidator.assertCanAccessCity(caller, report.getCityId());
            return report;
        }
        if (!caller.getId().equals(report.getReporterId())) {
            throw new AccessDeniedException("You can only view your own submitted reports.");
        }
        return report;
    }

    private City resolveSupportedActiveCity(String cityId) {
        City configured = cityRepository.findByCityId(cityId).orElse(null);
        if (configured == null && cityRepository.count() == 0) {
            configured = CityBootstrapRunner.buildDefaultIndianCities().stream()
                    .filter(c -> c.getCityId().equalsIgnoreCase(cityId))
                    .findFirst()
                    .orElse(null);
        }
        if (configured == null) {
            throw new IllegalArgumentException("City '" + cityId + "' is not yet supported on GroundTruth AI.");
        }
        if (!configured.isActive()) {
            throw new IllegalArgumentException("City '" + configured.getName() + "' (" + cityId + ") is not currently active for report submissions.");
        }
        return configured;
    }

    private String resolveCityPrefix(String cityId, City city) {
        if (city != null && city.getIncidentPrefix() != null && !city.getIncidentPrefix().isBlank()) {
            return city.getIncidentPrefix();
        }
        if (cityId.equalsIgnoreCase(appProperties.getCity().getDefaultId())) {
            return appProperties.getCity().getDefaultPrefix();
        }
        String alpha = cityId.replaceAll("[^A-Za-z]", "").toUpperCase();
        return alpha.substring(0, Math.min(3, alpha.length()));
    }

    private String buildTitle(IssueCategory category, String addressLabel) {
        String label = switch (category) {
            case POTHOLE_ROAD -> "Road Damage / Pothole";
            case GARBAGE -> "Garbage Accumulation";
            case WATER_LEAKAGE -> "Water Leakage";
            case BLOCKED_DRAINAGE -> "Blocked Drainage";
            case BROKEN_STREETLIGHT -> "Broken Streetlight";
            case OTHER_INFRASTRUCTURE -> "Public Infrastructure Issue";
        };
        if (addressLabel != null && !addressLabel.isBlank()) {
            return label + " — " + addressLabel.trim();
        }
        return label;
    }
}
