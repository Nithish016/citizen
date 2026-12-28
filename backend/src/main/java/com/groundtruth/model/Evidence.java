package com.groundtruth.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "evidence", indexes = {
        @Index(name = "idx_evidence_incident", columnList = "incident_id, uploaded_at"),
        @Index(name = "idx_evidence_report", columnList = "report_id, uploaded_at"),
        @Index(name = "idx_evidence_city", columnList = "city_id")
})
public class Evidence {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(name = "city_id", length = 64)
    private String cityId;

    @Column(name = "report_id", length = 64)
    private String reportId;

    @Column(name = "incident_id", length = 64)
    private String incidentId;

    @Column(length = 64)
    private String uploaderId;

    @Column(columnDefinition = "text")
    private String url;

    private String sanitizedFilename;
    private String originalFilename;
    @Column(length = 128)
    private String contentType;
    private long sizeBytes;
    @Column(name = "sha256_hash", length = 128)
    private String sha256Hash;
    @Column(length = 64, nullable = false)
    private String evidenceType = "CITIZEN_PHOTO";
    @Column(columnDefinition = "text")
    private String caption;
    private boolean verified;

    @Column(name = "uploaded_at")
    private Instant uploadedAt;

    @PrePersist
    protected void onCreate() {
        if (uploadedAt == null) uploadedAt = Instant.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCityId() { return cityId; }
    public void setCityId(String cityId) { this.cityId = cityId; }
    public String getReportId() { return reportId; }
    public void setReportId(String reportId) { this.reportId = reportId; }
    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String incidentId) { this.incidentId = incidentId; }
    public String getUploaderId() { return uploaderId; }
    public void setUploaderId(String uploaderId) { this.uploaderId = uploaderId; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getSanitizedFilename() { return sanitizedFilename; }
    public void setSanitizedFilename(String sanitizedFilename) { this.sanitizedFilename = sanitizedFilename; }
    public String getOriginalFilename() { return originalFilename; }
    public void setOriginalFilename(String originalFilename) { this.originalFilename = originalFilename; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public long getSizeBytes() { return sizeBytes; }
    public void setSizeBytes(long sizeBytes) { this.sizeBytes = sizeBytes; }
    public String getSha256Hash() { return sha256Hash; }
    public void setSha256Hash(String sha256Hash) { this.sha256Hash = sha256Hash; }
    public String getEvidenceType() { return evidenceType; }
    public void setEvidenceType(String evidenceType) { this.evidenceType = evidenceType; }
    public String getCaption() { return caption; }
    public void setCaption(String caption) { this.caption = caption; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
    public Instant getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(Instant uploadedAt) { this.uploadedAt = uploadedAt; }
}
