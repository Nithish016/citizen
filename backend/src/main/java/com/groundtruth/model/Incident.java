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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "incidents", indexes = {
        @Index(name = "idx_incidents_city_status_created", columnList = "city_id, status, created_at")
})
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(nullable = false, unique = true, length = 64)
    private String incidentCode;

    @Column(name = "city_id", nullable = false, length = 64)
    private String cityId;

    @Column(length = 64)
    private String wardId;
    @Column(length = 64)
    private String departmentId;
    @Column(length = 64)
    private String assignedReviewerId;
    private String assignedReviewerEmail;

    @Enumerated(EnumType.STRING)
    @Column(length = 64)
    private IssueCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "ai_category", length = 64)
    private AICategory aiCategory;

    @Column(length = 500)
    private String title;

    @Column(columnDefinition = "text")
    private String summary;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 64)
    private IncidentStatus status = IncidentStatus.SUBMITTED;

    @Column(nullable = false, length = 32)
    private String priority = "MEDIUM";
    private double priorityScore;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> priorityBreakdown = new LinkedHashMap<>();

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "x", column = @Column(name = "location_lng")),
            @AttributeOverride(name = "y", column = @Column(name = "location_lat"))
    })
    private GeoJsonPoint location;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> reportIds = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> contributorIds = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    private List<FusionRecord> fusionHistory = new ArrayList<>();

    private int reportCount = 1;
    private boolean verified;
    private String verifiedBy;
    private Instant verifiedAt;

    @Column(columnDefinition = "text")
    private String verificationNote;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> internalNotes = new ArrayList<>();

    @Column(name = "merged_into_incident_id", length = 64)
    private String mergedIntoIncidentId;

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

    public static class FusionRecord {
        private String mergeId;
        private String suggestionId;
        private String sourceIncidentId;
        private String sourceIncidentCode;
        private List<String> movedReportIds = new ArrayList<>();
        private String mergedBy;
        private Instant mergedAt;
        private boolean reversed;
        private String reversedBy;
        private Instant reversedAt;
        private String reversalReason;

        public String getMergeId() { return mergeId; }
        public void setMergeId(String mergeId) { this.mergeId = mergeId; }
        public String getSuggestionId() { return suggestionId; }
        public void setSuggestionId(String suggestionId) { this.suggestionId = suggestionId; }
        public String getSourceIncidentId() { return sourceIncidentId; }
        public void setSourceIncidentId(String sourceIncidentId) { this.sourceIncidentId = sourceIncidentId; }
        public String getSourceIncidentCode() { return sourceIncidentCode; }
        public void setSourceIncidentCode(String sourceIncidentCode) { this.sourceIncidentCode = sourceIncidentCode; }
        public List<String> getMovedReportIds() { return movedReportIds; }
        public void setMovedReportIds(List<String> movedReportIds) { this.movedReportIds = movedReportIds; }
        public String getMergedBy() { return mergedBy; }
        public void setMergedBy(String mergedBy) { this.mergedBy = mergedBy; }
        public Instant getMergedAt() { return mergedAt; }
        public void setMergedAt(Instant mergedAt) { this.mergedAt = mergedAt; }
        public boolean isReversed() { return reversed; }
        public void setReversed(boolean reversed) { this.reversed = reversed; }
        public String getReversedBy() { return reversedBy; }
        public void setReversedBy(String reversedBy) { this.reversedBy = reversedBy; }
        public Instant getReversedAt() { return reversedAt; }
        public void setReversedAt(Instant reversedAt) { this.reversedAt = reversedAt; }
        public String getReversalReason() { return reversalReason; }
        public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getIncidentCode() { return incidentCode; }
    public void setIncidentCode(String incidentCode) { this.incidentCode = incidentCode; }
    public String getCityId() { return cityId; }
    public void setCityId(String cityId) { this.cityId = cityId; }
    public String getWardId() { return wardId; }
    public void setWardId(String wardId) { this.wardId = wardId; }
    public String getDepartmentId() { return departmentId; }
    public void setDepartmentId(String departmentId) { this.departmentId = departmentId; }
    public String getAssignedReviewerId() { return assignedReviewerId; }
    public void setAssignedReviewerId(String assignedReviewerId) { this.assignedReviewerId = assignedReviewerId; }
    public String getAssignedReviewerEmail() { return assignedReviewerEmail; }
    public void setAssignedReviewerEmail(String assignedReviewerEmail) { this.assignedReviewerEmail = assignedReviewerEmail; }
    public IssueCategory getCategory() { return category; }
    public void setCategory(IssueCategory category) { this.category = category; }
    public AICategory getAiCategory() { return aiCategory; }
    public void setAiCategory(AICategory aiCategory) { this.aiCategory = aiCategory; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public IncidentStatus getStatus() { return status; }
    public void setStatus(IncidentStatus status) { this.status = status; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public double getPriorityScore() { return priorityScore; }
    public void setPriorityScore(double priorityScore) { this.priorityScore = priorityScore; }
    public Map<String, Object> getPriorityBreakdown() { return priorityBreakdown; }
    public void setPriorityBreakdown(Map<String, Object> priorityBreakdown) { this.priorityBreakdown = priorityBreakdown; }
    public GeoJsonPoint getLocation() { return location; }
    public void setLocation(GeoJsonPoint location) { this.location = location; }
    public List<String> getReportIds() { return reportIds; }
    public void setReportIds(List<String> reportIds) { this.reportIds = reportIds; }
    public List<String> getContributorIds() { return contributorIds; }
    public void setContributorIds(List<String> contributorIds) { this.contributorIds = contributorIds; }
    public List<FusionRecord> getFusionHistory() { return fusionHistory; }
    public void setFusionHistory(List<FusionRecord> fusionHistory) { this.fusionHistory = fusionHistory; }
    public int getReportCount() { return reportCount; }
    public void setReportCount(int reportCount) { this.reportCount = reportCount; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
    public String getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(String verifiedBy) { this.verifiedBy = verifiedBy; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getVerificationNote() { return verificationNote; }
    public void setVerificationNote(String verificationNote) { this.verificationNote = verificationNote; }
    public List<String> getInternalNotes() { return internalNotes; }
    public void setInternalNotes(List<String> internalNotes) { this.internalNotes = internalNotes; }
    public String getMergedIntoIncidentId() { return mergedIntoIncidentId; }
    public void setMergedIntoIncidentId(String mergedIntoIncidentId) { this.mergedIntoIncidentId = mergedIntoIncidentId; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
