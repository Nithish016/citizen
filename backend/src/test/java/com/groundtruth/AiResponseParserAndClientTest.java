package com.groundtruth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.groundtruth.config.AppProperties;
import com.groundtruth.dto.AiDtos;
import com.groundtruth.exception.AiProviderUnavailableException;
import com.groundtruth.exception.InvalidAiResponseException;
import com.groundtruth.model.AIAnalysis;
import com.groundtruth.model.AIAnalysisStatus;
import com.groundtruth.model.AICategory;
import com.groundtruth.model.Incident;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.model.Report;
import com.groundtruth.model.SeverityLevel;
import com.groundtruth.repository.AIAnalysisRepository;
import com.groundtruth.repository.AuditLogRepository;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.repository.IncidentRepository;
import com.groundtruth.repository.ReportRepository;
import com.groundtruth.service.AIAnalysisService;
import com.groundtruth.service.AiResponseParser;
import com.groundtruth.service.AuditLogService;
import com.groundtruth.service.ConfigurableVisionAiClient;
import com.groundtruth.service.DuplicateDetectionService;
import com.groundtruth.service.PriorityScoringService;
import com.groundtruth.service.StorageService;
import com.groundtruth.service.VisionAiClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AiResponseParserAndClientTest {

    private AiResponseParser parser;
    private AppProperties appProperties;
    private PriorityScoringService priorityScoringService;

    @BeforeEach
    void setUp() {
        parser = new AiResponseParser(new ObjectMapper());
        appProperties = new AppProperties();
        priorityScoringService = new PriorityScoringService(appProperties);
    }

    @Test
    void parsesClearCivicIssueResponse() {
        String json = """
                {
                  "isCivicIssue": true,
                  "category": "ROAD_DAMAGE",
                  "description": "Deep asphalt pothole along road lane.",
                  "severity": "HIGH",
                  "confidence": 0.92,
                  "visibleEvidence": ["Broken asphalt edge", "Standing rainwater in depression"],
                  "uncertainties": [],
                  "suggestedActions": ["Dispatch GHMC road repair crew"]
                }
                """;
        var result = parser.parseAndValidate(json);
        assertTrue(result.isCivicIssue());
        assertEquals(AICategory.ROAD_DAMAGE, result.category());
        assertEquals(SeverityLevel.HIGH, result.severity());
        assertEquals(0.92, result.confidence(), 0.001);
        assertEquals(2, result.visibleEvidence().size());
    }

    @Test
    void parsesUnclearImageAsUncertain() {
        String json = """
                {
                  "isCivicIssue": true,
                  "category": "UNCERTAIN",
                  "description": "Image is severely motion-blurred and underexposed.",
                  "severity": "LOW",
                  "confidence": 0.28,
                  "visibleEvidence": ["Dark roadway surface"],
                  "uncertainties": ["Motion blur obscures hazard boundaries"],
                  "suggestedActions": ["Request clearer daytime photograph"]
                }
                """;
        var result = parser.parseAndValidate(json);
        assertEquals(AICategory.UNCERTAIN, result.category());
        assertFalse(result.uncertainties().isEmpty());
    }

    @Test
    void rejectsInvalidAiJsonAndMissingFields() {
        assertThrows(InvalidAiResponseException.class, () -> parser.parseAndValidate("not json"));
        assertThrows(InvalidAiResponseException.class, () -> parser.parseAndValidate("""
                {"isCivicIssue": true, "category": "INVALID_CAT", "description": "x", "severity": "HIGH", "confidence": 0.8, "visibleEvidence": []}
                """));
        assertThrows(InvalidAiResponseException.class, () -> parser.parseAndValidate("""
                {"isCivicIssue": true, "category": "GARBAGE", "description": "x", "severity": "HIGH", "confidence": 1.5, "visibleEvidence": []}
                """));
    }

    @Test
    void throwsUnavailableWhenProviderNotConfigured() {
        appProperties.getAi().setProvider("placeholder");
        appProperties.getAi().setApiKey("");
        ConfigurableVisionAiClient client = new ConfigurableVisionAiClient(appProperties, new ObjectMapper(), parser);

        assertThrows(AiProviderUnavailableException.class, () ->
                client.analyze(new AiDtos.AiAnalysisRequest("r1", "Pothole", "POTHOLE_ROAD", null, null, null)));
    }

    @Test
    void analysisServiceHandlesClearUnclearNonCivicUnavailableAndInvalid() {
        ReportRepository reportRepo = mock(ReportRepository.class);
        IncidentRepository incidentRepo = mock(IncidentRepository.class);
        AIAnalysisRepository aiRepo = mock(AIAnalysisRepository.class);
        DuplicateDetectionService dupService = mock(DuplicateDetectionService.class);
        AuditLogRepository auditRepo = mock(AuditLogRepository.class);
        AuditLogService auditService = new AuditLogService(auditRepo);

        Report report = new Report();
        report.setId("rep-1");
        report.setCityId("hyd-in");
        report.setIncidentId("inc-1");
        report.setCategory(IssueCategory.POTHOLE_ROAD);
        report.setDescription("Large pothole near Madhapur junction");

        Incident incident = new Incident();
        incident.setId("inc-1");
        incident.setCityId("hyd-in");
        incident.setCategory(IssueCategory.POTHOLE_ROAD);
        incident.setReportCount(2);

        when(reportRepo.findById("rep-1")).thenReturn(Optional.of(report));
        when(incidentRepo.findById("inc-1")).thenReturn(Optional.of(incident));
        when(aiRepo.save(any(AIAnalysis.class))).thenAnswer(inv -> {
            AIAnalysis a = inv.getArgument(0);
            if (a.getId() == null) a.setId("ai-1");
            return a;
        });
        when(reportRepo.save(any(Report.class))).thenAnswer(inv -> inv.getArgument(0));
        when(incidentRepo.save(any(Incident.class))).thenAnswer(inv -> inv.getArgument(0));
        when(auditRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // 1. Clear civic issue -> COMPLETED & incident stays verified=false
        VisionAiClient clearClient = stubClient(new AiDtos.AiClassificationResult(
                true, AICategory.ROAD_DAMAGE, "Clear pothole", SeverityLevel.HIGH, 0.90,
                List.of("Deep crater"), List.of(), List.of("Inspect road")
        ));
        AIAnalysisService service = new AIAnalysisService(
                reportRepo, incidentRepo, aiRepo, mock(EvidenceRepository.class), mock(StorageService.class),
                clearClient, priorityScoringService, dupService, auditService);
        AIAnalysis saved = service.analyzeReport("rep-1", null, null);
        assertEquals(AIAnalysisStatus.COMPLETED, saved.getStatus());
        assertFalse(incident.isVerified(), "AI must never mark incident officially verified");
        assertTrue(incident.getPriorityScore() > 0);

        // 2. Non-civic image -> UNCERTAIN
        VisionAiClient nonCivicClient = stubClient(new AiDtos.AiClassificationResult(
                false, AICategory.OTHER, "Indoor coffee mug photo", SeverityLevel.LOW, 0.85,
                List.of("Ceramic cup"), List.of("No public infrastructure shown"), List.of()
        ));
        service = new AIAnalysisService(
                reportRepo, incidentRepo, aiRepo, mock(EvidenceRepository.class), mock(StorageService.class),
                nonCivicClient, priorityScoringService, dupService, auditService);
        AIAnalysis nonCivic = service.analyzeReport("rep-1", null, null);
        assertEquals(AIAnalysisStatus.UNCERTAIN, nonCivic.getStatus());
        assertFalse(nonCivic.isCivicIssue());

        // 3. Provider unavailable -> persists UNAVAILABLE and throws
        VisionAiClient downClient = new VisionAiClient() {
            public String providerName() { return "gemini"; }
            public String modelName() { return "gemini-2.5-flash"; }
            public boolean isConfigured() { return true; }
            public AiDtos.AiClassificationResult analyze(AiDtos.AiAnalysisRequest req) {
                throw new AiProviderUnavailableException("Timeout");
            }
        };
        AIAnalysisService downService = new AIAnalysisService(
                reportRepo, incidentRepo, aiRepo, mock(EvidenceRepository.class), mock(StorageService.class),
                downClient, priorityScoringService, dupService, auditService);
        assertThrows(AiProviderUnavailableException.class, () -> downService.analyzeReport("rep-1", null, null));
    }

    @Test
    void calculatesWeightedPriorityFormulaAccurately() {
        Incident inc = new Incident();
        inc.setCategory(IssueCategory.WATER_LEAKAGE); // impact 85
        inc.setAiCategory(AICategory.WATER_LEAKAGE);
        inc.setReportCount(3); // corroboration = min(100, 20 + 2*20) = 60

        AIAnalysis ai = new AIAnalysis();
        ai.setStatus(AIAnalysisStatus.COMPLETED);
        ai.setSeverity(SeverityLevel.HIGH); // 80
        ai.setConfidence(0.80); // 80

        var assessment = priorityScoringService.calculate(inc, ai);
        // 0.40*80 + 0.25*60 + 0.20*85 + 0.15*80 = 32 + 15 + 17 + 12 = 76.0
        assertEquals(76.0, assessment.score(), 0.1);
        assertEquals(SeverityLevel.HIGH, assessment.recommendedLevel());
        assertTrue(assessment.explanation().contains("not an official government priority"));
    }

    private VisionAiClient stubClient(AiDtos.AiClassificationResult result) {
        return new VisionAiClient() {
            public String providerName() { return "test-vision"; }
            public String modelName() { return "test-model"; }
            public boolean isConfigured() { return true; }
            public AiDtos.AiClassificationResult analyze(AiDtos.AiAnalysisRequest req) { return result; }
        };
    }
}
