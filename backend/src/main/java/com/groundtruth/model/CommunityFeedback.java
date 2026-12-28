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
@Table(name = "community_feedback", indexes = {
        @Index(name = "idx_feedback_city", columnList = "city_id, created_at"),
        @Index(name = "idx_feedback_incident", columnList = "incident_id, created_at"),
        @Index(name = "idx_feedback_user", columnList = "user_id, created_at")
})
public class CommunityFeedback {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(name = "city_id", length = 64)
    private String cityId;

    @Column(name = "incident_id", length = 64)
    private String incidentId;

    @Column(length = 64)
    private String reportId;

    @Column(name = "user_id", length = 64)
    private String userId;

    /**
     * EXPERIENCE_RATING | INCORRECT_AI | INCORRECT_LOCATION | DUPLICATE_REPORT | SUGGESTION | INAPPROPRIATE_CONTENT
     */
    @Column(length = 64, nullable = false)
    private String feedbackType = "EXPERIENCE_RATING";
    private Integer rating; // Optional 1 to 5
    private boolean resolvedToSatisfaction;
    @Column(columnDefinition = "text")
    private String comment;

    @Column(length = 64, nullable = false)
    private String adminStatus = "OPEN"; // OPEN | REVIEWED | ACTIONED | DISMISSED
    @Column(columnDefinition = "text")
    private String adminResponse;
    private String reviewedBy;
    private Instant reviewedAt;

    @Column(name = "created_at")
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCityId() { return cityId; }
    public void setCityId(String cityId) { this.cityId = cityId; }
    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String incidentId) { this.incidentId = incidentId; }
    public String getReportId() { return reportId; }
    public void setReportId(String reportId) { this.reportId = reportId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getFeedbackType() { return feedbackType; }
    public void setFeedbackType(String feedbackType) { this.feedbackType = feedbackType; }
    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
    public int getRatingOrZero() { return rating != null ? rating : 0; }
    public boolean isResolvedToSatisfaction() { return resolvedToSatisfaction; }
    public void setResolvedToSatisfaction(boolean resolvedToSatisfaction) { this.resolvedToSatisfaction = resolvedToSatisfaction; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public String getAdminStatus() { return adminStatus; }
    public void setAdminStatus(String adminStatus) { this.adminStatus = adminStatus; }
    public String getAdminResponse() { return adminResponse; }
    public void setAdminResponse(String adminResponse) { this.adminResponse = adminResponse; }
    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
