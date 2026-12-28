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
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "incident_reviews", indexes = {
        @Index(name = "idx_reviews_incident", columnList = "incident_id, created_at"),
        @Index(name = "idx_reviews_city", columnList = "city_id, created_at")
})
public class IncidentReview {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(name = "incident_id", length = 64)
    private String incidentId;

    @Column(name = "city_id", length = 64)
    private String cityId;

    @Column(length = 64)
    private String reviewerId;
    private String reviewerEmail;
    @Enumerated(EnumType.STRING)
    @Column(length = 64)
    private Role reviewerRole;

    @Column(length = 64)
    private String actionType; // VERIFY, OVERRIDE_CLASSIFICATION, ADJUST_PRIORITY, DUPLICATE_ACCEPT, DUPLICATE_REJECT, MERGE_REVERSAL
    @Enumerated(EnumType.STRING)
    @Column(length = 64)
    private AICategory previousCategory;
    @Enumerated(EnumType.STRING)
    @Column(length = 64)
    private AICategory updatedCategory;
    @Enumerated(EnumType.STRING)
    @Column(length = 64)
    private SeverityLevel previousSeverity;
    @Enumerated(EnumType.STRING)
    @Column(length = 64)
    private SeverityLevel updatedSeverity;
    private double previousPriorityScore;
    private double updatedPriorityScore;
    private boolean verifiedDecision;
    @Column(columnDefinition = "text")
    private String notes;

    @Column(name = "created_at")
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String incidentId) { this.incidentId = incidentId; }
    public String getCityId() { return cityId; }
    public void setCityId(String cityId) { this.cityId = cityId; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewerEmail() { return reviewerEmail; }
    public void setReviewerEmail(String reviewerEmail) { this.reviewerEmail = reviewerEmail; }
    public Role getReviewerRole() { return reviewerRole; }
    public void setReviewerRole(Role reviewerRole) { this.reviewerRole = reviewerRole; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public AICategory getPreviousCategory() { return previousCategory; }
    public void setPreviousCategory(AICategory previousCategory) { this.previousCategory = previousCategory; }
    public AICategory getUpdatedCategory() { return updatedCategory; }
    public void setUpdatedCategory(AICategory updatedCategory) { this.updatedCategory = updatedCategory; }
    public SeverityLevel getPreviousSeverity() { return previousSeverity; }
    public void setPreviousSeverity(SeverityLevel previousSeverity) { this.previousSeverity = previousSeverity; }
    public SeverityLevel getUpdatedSeverity() { return updatedSeverity; }
    public void setUpdatedSeverity(SeverityLevel updatedSeverity) { this.updatedSeverity = updatedSeverity; }
    public double getPreviousPriorityScore() { return previousPriorityScore; }
    public void setPreviousPriorityScore(double previousPriorityScore) { this.previousPriorityScore = previousPriorityScore; }
    public double getUpdatedPriorityScore() { return updatedPriorityScore; }
    public void setUpdatedPriorityScore(double updatedPriorityScore) { this.updatedPriorityScore = updatedPriorityScore; }
    public boolean isVerifiedDecision() { return verifiedDecision; }
    public void setVerifiedDecision(boolean verifiedDecision) { this.verifiedDecision = verifiedDecision; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
