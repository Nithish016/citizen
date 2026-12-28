package com.groundtruth.service;

import com.groundtruth.dto.AiDtos;
import com.groundtruth.exception.AiProviderUnavailableException;
import com.groundtruth.exception.InvalidAiResponseException;
import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.AIAnalysisStatus;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.Evidence;
import com.groundtruth.model.Report;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Service
public class AIAnalysisService {

    private final ReportRepository reportRepository;
    private final IncidentRepository incidentRepository;
    private final AIAnalysisRepository aiAnalysisRepository;
    private final EvidenceRepository evidenceRepository;
    private final StorageService storageService;
    private final VisionAiClient visionAiClient;
    private final AIUsagePolicyService usagePolicyService;
    private final PriorityScoringService priorityScoringService;
    private final DuplicateDetectionService duplicateDetectionService;
    private final AuditLogService auditLogService;

    @Autowired(required = false)
    private MonitoringService monitoringService;

    public AIAnalysisService(ReportRepository reportRepository,
                             IncidentRepository incidentRepository,
                             AIAnalysisRepository aiAnalysisRepository,
                             EvidenceRepository evidenceRepository,
                             StorageService storageService,
                             VisionAiClient visionAiClient,
                             PriorityScoringService priorityScoringService,
                             DuplicateDetectionService duplicateDetectionService,
                             AuditLogService auditLogService) {
        this(reportRepository, incidentRepository, aiAnalysisRepository, evidenceRepository,
                storageService, visionAiClient, null, priorityScoringService,
                duplicateDetectionService, auditLogService);
    }

    @Autowired
    public AIAnalysisService(ReportRepository reportRepository,
                             IncidentRepository incidentRepository,
                             AIAnalysisRepository aiAnalysisRepository,
                             EvidenceRepository evidenceRepository,
                             StorageService storageService,
                             VisionAiClient visionAiClient,
                             AIUsagePolicyService usagePolicyService,
                             PriorityScoringService priorityScoringService,
                             DuplicateDetectionService duplicateDetectionService,
                             AuditLogService auditLogService) {
        this.reportRepository = reportRepository;
        this.incidentRepository = incidentRepository;
        this.aiAnalysisRepository = aiAnalysisRepository;
        this.evidenceRepository = evidenceRepository;
        this.storageService = storageService;
        this.visionAiClient = visionAiClient;
        this.usagePolicyService = usagePolicyService;
        this.priorityScoringService = priorityScoringService;
        this.duplicateDetectionService = duplicateDetectionService;
        this.auditLogService = auditLogService;
    }

    @Async("aiTaskExecutor")
    public CompletableFuture<AIAnalysis> analyzeReportAsync(String reportId, UserPrincipal actor) {
        try {
            return CompletableFuture.completedFuture(analyzeReport(reportId, null, actor));
        } catch (RuntimeException ex) {
            return CompletableFuture.failedFuture(ex);
        }
    }

    public AIAnalysis analyzeReport(String reportId, byte[] overrideImageBytes, UserPrincipal actor) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));

        byte[] imageBytes = overrideImageBytes != null ? overrideImageBytes : loadSanitizedEvidenceBytes(report);
        String declaredCategory = report.getCategory() != null ? report.getCategory().name() : "OTHER_INFRASTRUCTURE";

        AIAnalysis record = new AIAnalysis();
        record.setReportId(report.getId());
        record.setIncidentId(report.getIncidentId());
        record.setCityId(report.getCityId());
        record.setProvider(visionAiClient.providerName());
        record.setModel(visionAiClient.modelName());
        record.setAnalyzedAt(Instant.now());

        long startedNs = System.nanoTime();
        try {
            if (usagePolicyService != null) {
                usagePolicyService.checkAndConsumeQuota(report.getCityId());
            }

            AiDtos.AiClassificationResult result = visionAiClient.analyze(
                    new AiDtos.AiAnalysisRequest(
                            report.getId(),
                            report.getDescription(),
                            declaredCategory,
                            imageBytes,
                            report.getImageContentType(),
                            report.getImageUrl()
                    )
            );

            long latencyMs = (System.nanoTime() - startedNs) / 1_000_000L;
            boolean uncertain = !result.isCivicIssue() || result.category() == AICategory.UNCERTAIN;
            record.setStatus(uncertain ? AIAnalysisStatus.UNCERTAIN : AIAnalysisStatus.COMPLETED);
            record.setCivicIssue(result.isCivicIssue());
            record.setCategory(result.category());
            record.setDescription(result.description());
            record.setSeverity(result.severity());
            record.setConfidence(result.confidence());
            record.setVisibleEvidence(result.visibleEvidence());
            record.setUncertainties(result.uncertainties());
            record.setSuggestedActions(result.suggestedActions());
            record.setLatencyMs(latencyMs);
            record.setEstimatedCostUsd(usagePolicyService != null ? usagePolicyService.estimatedCostPerCall() : 0.0);

            AIAnalysis saved = aiAnalysisRepository.save(record);

            report.setAiAnalysisId(saved.getId());
            report.setAiCategory(saved.getCategory());
            reportRepository.save(report);

            if (report.getIncidentId() != null) {
                incidentRepository.findById(report.getIncidentId()).ifPresent(incident -> {
                    incident.setAiCategory(saved.getCategory());
                    var assessment = priorityScoringService.calculate(incident, saved);
                    incident.setPriorityScore(assessment.score());
                    incident.setPriority(assessment.recommendedLevel().name());
                    incident.setPriorityBreakdown(assessment.breakdown());
                    incidentRepository.save(incident);
                });
            }

            duplicateDetectionService.detectForReport(report);

            auditLogService.record(report.getCityId(), actor, "AI_ANALYSIS_COMPLETED",
                    "Report", report.getId(),
                    Map.of(
                            "analysisId", saved.getId(),
                            "status", saved.getStatus().name(),
                            "category", saved.getCategory().name(),
                            "confidence", saved.getConfidence(),
                            "latencyMs", latencyMs
                    ));
            if (monitoringService != null) monitoringService.recordAiOutcome(true);
            return saved;

        } catch (AiProviderUnavailableException ex) {
            if (monitoringService != null) monitoringService.recordAiOutcome(false);
            record.setStatus(AIAnalysisStatus.UNAVAILABLE);
            record.setErrorMessage(ex.getMessage());
            record.setLatencyMs((System.nanoTime() - startedNs) / 1_000_000L);
            AIAnalysis saved = aiAnalysisRepository.save(record);
            report.setAiAnalysisId(saved.getId());
            reportRepository.save(report);
            auditLogService.record(report.getCityId(), actor, "AI_ANALYSIS_UNAVAILABLE",
                    "Report", report.getId(), Map.of("reason", ex.getMessage()));
            throw ex;
        } catch (InvalidAiResponseException ex) {
            if (monitoringService != null) monitoringService.recordAiOutcome(false);
            record.setStatus(AIAnalysisStatus.FAILED);
            record.setErrorMessage(ex.getMessage());
            record.setLatencyMs((System.nanoTime() - startedNs) / 1_000_000L);
            AIAnalysis saved = aiAnalysisRepository.save(record);
            report.setAiAnalysisId(saved.getId());
            reportRepository.save(report);
            auditLogService.record(report.getCityId(), actor, "AI_ANALYSIS_INVALID_RESPONSE",
                    "Report", report.getId(), Map.of("reason", ex.getMessage()));
            throw ex;
        }
    }

    public AIAnalysis getLatestAnalysisForReport(String reportId) {
        if (!reportRepository.existsById(reportId)) {
            throw new ResourceNotFoundException("Report not found: " + reportId);
        }
        return aiAnalysisRepository.findTopByReportIdOrderByCreatedAtDesc(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("No AI analysis recorded for report: " + reportId));
    }

    public AiDtos.AIAnalysisResponse toDto(AIAnalysis a) {
        if (a == null) return null;
        return new AiDtos.AIAnalysisResponse(
                a.getId(),
                a.getReportId(),
                a.getIncidentId(),
                a.getProvider(),
                a.getModel(),
                a.getStatus(),
                a.isCivicIssue(),
                a.getCategory(),
                a.getDescription(),
                a.getSeverity(),
                a.getConfidence(),
                a.getVisibleEvidence(),
                a.getUncertainties(),
                a.getSuggestedActions(),
                a.getErrorMessage(),
                a.getAnalyzedAt()
        );
    }

    private byte[] loadSanitizedEvidenceBytes(Report report) {
        try {
            List<Evidence> items = evidenceRepository.findByReportIdOrderByUploadedAtDesc(report.getId());
            if (!items.isEmpty() && items.get(0).getSanitizedFilename() != null) {
                return storageService.loadSanitizedBytes(items.get(0).getSanitizedFilename());
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
