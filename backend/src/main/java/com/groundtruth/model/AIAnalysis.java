package com.groundtruth.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ai_analyses", indexes = {
        @Index(name = "idx_ai_analyses_city_cat", columnList = "city_id, category"),
        @Index(name = "idx_ai_analyses_report", columnList = "report_id"),
        @Index(name = "idx_ai_analyses_incident", columnList = "incident_id")
})
public class AIAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(name = "report_id", length = 64)
    private String reportId;

    @Column(name = "incident_id", length = 64)
    private String incidentId;

    @Column(name = "city_id", length = 64)
    private String cityId;

    @Column(length = 128)
    private String provider;
    @Column(length = 128)
    private String model;

    @Enumerated(EnumType.STRING)
    @Column(length = 64)
    private AIAnalysisStatus status;

    private boolean civicIssue;

    @Enumerated(EnumType.STRING)
    @Column(length = 64)
    private AICategory category;

    @Column(columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(length = 64)
    private SeverityLevel severity;

    private double confidence;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> visibleEvidence = new ArrayList<>();
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> uncertainties = new ArrayList<>();
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> suggestedActions = new ArrayList<>();

    @Column(columnDefinition = "text")
    private String errorMessage;
    private double estimatedCostUsd;
    private long latencyMs;
    private Instant analyzedAt;

    private Instant createdAt;
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getReportId() { return reportId; }
    public void setReportId(String reportId) { this.reportId = reportId; }
    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String incidentId) { this.incidentId = incidentId; }
    public String getCityId() { return cityId; }
    public void setCityId(String cityId) { this.cityId = cityId; }
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public AIAnalysisStatus getStatus() { return status; }
    public void setStatus(AIAnalysisStatus status) { this.status = status; }
    public boolean isCivicIssue() { return civicIssue; }
    public void setCivicIssue(boolean civicIssue) { this.civicIssue = civicIssue; }
    public AICategory getCategory() { return category; }
    public void setCategory(AICategory category) { this.category = category; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public SeverityLevel getSeverity() { return severity; }
    public void setSeverity(SeverityLevel severity) { this.severity = severity; }
    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
    public List<String> getVisibleEvidence() { return visibleEvidence; }
    public void setVisibleEvidence(List<String> visibleEvidence) { this.visibleEvidence = visibleEvidence; }
    public List<String> getUncertainties() { return uncertainties; }
    public void setUncertainties(List<String> uncertainties) { this.uncertainties = uncertainties; }
    public List<String> getSuggestedActions() { return suggestedActions; }
    public void setSuggestedActions(List<String> suggestedActions) { this.suggestedActions = suggestedActions; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public double getEstimatedCostUsd() { return estimatedCostUsd; }
    public void setEstimatedCostUsd(double estimatedCostUsd) { this.estimatedCostUsd = estimatedCostUsd; }
    public long getLatencyMs() { return latencyMs; }
    public void setLatencyMs(long latencyMs) { this.latencyMs = latencyMs; }
    public Instant getAnalyzedAt() { return analyzedAt; }
    public void setAnalyzedAt(Instant analyzedAt) { this.analyzedAt = analyzedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
