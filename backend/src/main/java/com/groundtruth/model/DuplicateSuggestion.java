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
@Table(name = "duplicate_suggestions", indexes = {
        @Index(name = "idx_dup_target_status", columnList = "target_incident_id, status"),
        @Index(name = "idx_dup_city", columnList = "city_id")
})
public class DuplicateSuggestion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(name = "city_id", length = 64)
    private String cityId;

    @Column(name = "target_incident_id", length = 64)
    private String targetIncidentId;
    @Column(length = 64)
    private String targetIncidentCode;

    @Column(length = 64)
    private String candidateIncidentId;
    @Column(length = 64)
    private String candidateIncidentCode;

    @Column(length = 64)
    private String sourceReportId;
    @Column(length = 64)
    private String sourceReportReferenceCode;
    @Column(length = 64)
    private String candidateReportId;
    @Column(length = 64)
    private String candidateReportReferenceCode;

    private double similarityScore;
    private double distanceMeters;
    private boolean matchingCategory;
    @Enumerated(EnumType.STRING)
    @Column(length = 64)
    private AICategory category;

    private Double imageSimilarityScore;
    private double descriptionSimilarityScore;
    private double timeProximityScore;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> similarityReasons = new ArrayList<>();
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> originalReportReferences = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 64)
    private DuplicateDecisionStatus status = DuplicateDecisionStatus.PENDING;

    private String reviewedBy;
    @Column(columnDefinition = "text")
    private String reviewNote;
    private Instant reviewedAt;
    private String reversedBy;
    @Column(columnDefinition = "text")
    private String reversalNote;
    private Instant reversedAt;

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
    public String getCityId() { return cityId; }
    public void setCityId(String cityId) { this.cityId = cityId; }
    public String getTargetIncidentId() { return targetIncidentId; }
    public void setTargetIncidentId(String targetIncidentId) { this.targetIncidentId = targetIncidentId; }
    public String getTargetIncidentCode() { return targetIncidentCode; }
    public void setTargetIncidentCode(String targetIncidentCode) { this.targetIncidentCode = targetIncidentCode; }
    public String getCandidateIncidentId() { return candidateIncidentId; }
    public void setCandidateIncidentId(String candidateIncidentId) { this.candidateIncidentId = candidateIncidentId; }
    public String getCandidateIncidentCode() { return candidateIncidentCode; }
    public void setCandidateIncidentCode(String candidateIncidentCode) { this.candidateIncidentCode = candidateIncidentCode; }
    public String getSourceReportId() { return sourceReportId; }
    public void setSourceReportId(String sourceReportId) { this.sourceReportId = sourceReportId; }
    public String getSourceReportReferenceCode() { return sourceReportReferenceCode; }
    public void setSourceReportReferenceCode(String sourceReportReferenceCode) { this.sourceReportReferenceCode = sourceReportReferenceCode; }
    public String getCandidateReportId() { return candidateReportId; }
    public void setCandidateReportId(String candidateReportId) { this.candidateReportId = candidateReportId; }
    public String getCandidateReportReferenceCode() { return candidateReportReferenceCode; }
    public void setCandidateReportReferenceCode(String candidateReportReferenceCode) { this.candidateReportReferenceCode = candidateReportReferenceCode; }
    public double getSimilarityScore() { return similarityScore; }
    public void setSimilarityScore(double similarityScore) { this.similarityScore = similarityScore; }
    public double getDistanceMeters() { return distanceMeters; }
    public void setDistanceMeters(double distanceMeters) { this.distanceMeters = distanceMeters; }
    public boolean isMatchingCategory() { return matchingCategory; }
    public void setMatchingCategory(boolean matchingCategory) { this.matchingCategory = matchingCategory; }
    public AICategory getCategory() { return category; }
    public void setCategory(AICategory category) { this.category = category; }
    public Double getImageSimilarityScore() { return imageSimilarityScore; }
    public void setImageSimilarityScore(Double imageSimilarityScore) { this.imageSimilarityScore = imageSimilarityScore; }
    public double getDescriptionSimilarityScore() { return descriptionSimilarityScore; }
    public void setDescriptionSimilarityScore(double descriptionSimilarityScore) { this.descriptionSimilarityScore = descriptionSimilarityScore; }
    public double getTimeProximityScore() { return timeProximityScore; }
    public void setTimeProximityScore(double timeProximityScore) { this.timeProximityScore = timeProximityScore; }
    public List<String> getSimilarityReasons() { return similarityReasons; }
    public void setSimilarityReasons(List<String> similarityReasons) { this.similarityReasons = similarityReasons; }
    public List<String> getOriginalReportReferences() { return originalReportReferences; }
    public void setOriginalReportReferences(List<String> originalReportReferences) { this.originalReportReferences = originalReportReferences; }
    public DuplicateDecisionStatus getStatus() { return status; }
    public void setStatus(DuplicateDecisionStatus status) { this.status = status; }
    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }
    public String getReviewNote() { return reviewNote; }
    public void setReviewNote(String reviewNote) { this.reviewNote = reviewNote; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReversedBy() { return reversedBy; }
    public void setReversedBy(String reversedBy) { this.reversedBy = reversedBy; }
    public String getReversalNote() { return reversalNote; }
    public void setReversalNote(String reversalNote) { this.reversalNote = reversalNote; }
    public Instant getReversedAt() { return reversedAt; }
    public void setReversedAt(Instant reversedAt) { this.reversedAt = reversedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
