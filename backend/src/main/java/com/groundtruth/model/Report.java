package com.groundtruth.model;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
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
@Table(name = "reports", indexes = {
        @Index(name = "idx_reports_city_status_created", columnList = "city_id, status, created_at"),
        @Index(name = "idx_reports_reporter_created", columnList = "reporter_id, created_at"),
        @Index(name = "idx_reports_incident_id", columnList = "incident_id")
})
public class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(nullable = false, unique = true, length = 64)
    private String referenceCode;

    @Column(name = "city_id", nullable = false, length = 64)
    private String cityId;

    @Column(length = 64)
    private String wardId;

    @Column(name = "reporter_id", length = 64)
    private String reporterId;

    private String reporterEmail;

    @Column(name = "incident_id", length = 64)
    private String incidentId;

    @Column(length = 64)
    private String originalIncidentId;

    @Enumerated(EnumType.STRING)
    @Column(length = 64)
    private IssueCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "ai_category", length = 64)
    private AICategory aiCategory;

    @Column(name = "ai_analysis_id", length = 64)
    private String aiAnalysisId;

    @Column(columnDefinition = "text")
    private String description;

    @Column(length = 500)
    private String addressLabel;

    @Column(columnDefinition = "text")
    private String imageUrl;

    @Column(length = 128)
    private String imageContentType;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "x", column = @Column(name = "location_lng")),
            @AttributeOverride(name = "y", column = @Column(name = "location_lat"))
    })
    private GeoJsonPoint location;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> evidenceIds = new ArrayList<>();

    @Column(nullable = false, length = 64)
    private String status = "SUBMITTED";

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
    public String getReferenceCode() { return referenceCode; }
    public void setReferenceCode(String referenceCode) { this.referenceCode = referenceCode; }
    public String getCityId() { return cityId; }
    public void setCityId(String cityId) { this.cityId = cityId; }
    public String getWardId() { return wardId; }
    public void setWardId(String wardId) { this.wardId = wardId; }
    public String getReporterId() { return reporterId; }
    public void setReporterId(String reporterId) { this.reporterId = reporterId; }
    public String getReporterEmail() { return reporterEmail; }
    public void setReporterEmail(String reporterEmail) { this.reporterEmail = reporterEmail; }
    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String incidentId) { this.incidentId = incidentId; }
    public String getOriginalIncidentId() { return originalIncidentId; }
    public void setOriginalIncidentId(String originalIncidentId) { this.originalIncidentId = originalIncidentId; }
    public IssueCategory getCategory() { return category; }
    public void setCategory(IssueCategory category) { this.category = category; }
    public AICategory getAiCategory() { return aiCategory; }
    public void setAiCategory(AICategory aiCategory) { this.aiCategory = aiCategory; }
    public String getAiAnalysisId() { return aiAnalysisId; }
    public void setAiAnalysisId(String aiAnalysisId) { this.aiAnalysisId = aiAnalysisId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getAddressLabel() { return addressLabel; }
    public void setAddressLabel(String addressLabel) { this.addressLabel = addressLabel; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getImageContentType() { return imageContentType; }
    public void setImageContentType(String imageContentType) { this.imageContentType = imageContentType; }
    public GeoJsonPoint getLocation() { return location; }
    public void setLocation(GeoJsonPoint location) { this.location = location; }
    public List<String> getEvidenceIds() { return evidenceIds; }
    public void setEvidenceIds(List<String> evidenceIds) { this.evidenceIds = evidenceIds; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
