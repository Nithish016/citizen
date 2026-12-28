package com.groundtruth.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "incident_comments", indexes = {
        @Index(name = "idx_incident_comments_incident", columnList = "incident_id, created_at")
})
public class IncidentComment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(length = 64)
    private String cityId;

    @Column(name = "incident_id", length = 64)
    private String incidentId;

    @Column(length = 64)
    private String authorUserId;
    @Column(length = 128)
    private String authorDisplayLabel; // Public-safe masked citizen alias
    @Column(columnDefinition = "text")
    private String content;

    private int helpfulCount = 0;
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> helpfulUserIds = new ArrayList<>();
    private int spamReportCount = 0;
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> flaggedUserIds = new ArrayList<>();

    @Column(length = 64, nullable = false)
    private String moderationStatus = "VISIBLE"; // VISIBLE | FLAGGED | HIDDEN
    private String moderatedBy;
    @Column(columnDefinition = "text")
    private String moderationNote;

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
    public String getAuthorUserId() { return authorUserId; }
    public void setAuthorUserId(String authorUserId) { this.authorUserId = authorUserId; }
    public String getAuthorDisplayLabel() { return authorDisplayLabel; }
    public void setAuthorDisplayLabel(String authorDisplayLabel) { this.authorDisplayLabel = authorDisplayLabel; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public int getHelpfulCount() { return helpfulCount; }
    public void setHelpfulCount(int helpfulCount) { this.helpfulCount = helpfulCount; }
    public List<String> getHelpfulUserIds() { return helpfulUserIds; }
    public void setHelpfulUserIds(List<String> helpfulUserIds) { this.helpfulUserIds = helpfulUserIds; }
    public int getSpamReportCount() { return spamReportCount; }
    public void setSpamReportCount(int spamReportCount) { this.spamReportCount = spamReportCount; }
    public List<String> getFlaggedUserIds() { return flaggedUserIds; }
    public void setFlaggedUserIds(List<String> flaggedUserIds) { this.flaggedUserIds = flaggedUserIds; }
    public String getModerationStatus() { return moderationStatus; }
    public void setModerationStatus(String moderationStatus) { this.moderationStatus = moderationStatus; }
    public String getModeratedBy() { return moderatedBy; }
    public void setModeratedBy(String moderatedBy) { this.moderatedBy = moderatedBy; }
    public String getModerationNote() { return moderationNote; }
    public void setModerationNote(String moderationNote) { this.moderationNote = moderationNote; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
