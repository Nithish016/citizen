package com.groundtruth.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import java.util.Map;

@Entity
@Table(name = "improvement_tasks", indexes = {
        @Index(name = "idx_improvement_tasks_city", columnList = "city_id, created_at")
})
public class ImprovementTask {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(name = "city_id", length = 64)
    private String cityId;

    @Column(length = 64)
    private String sourceFeedbackId;
    private String title;
    @Column(columnDefinition = "text")
    private String description;
    @Column(length = 64)
    private String itemType; // BUG | FEATURE_REQUEST | IMPROVEMENT
    @Column(length = 32)
    private String priority; // LOW | MEDIUM | HIGH | CRITICAL
    @Column(length = 64, nullable = false)
    private String status = "OPEN"; // OPEN | TRIAGED | IN_PROGRESS | COMPLETED
    private String assignedOwner;
    @JdbcTypeCode(SqlTypes.JSON)
    private List<Map<String, Object>> changeHistory = new ArrayList<>();

    @Column(name = "created_at")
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
    public String getSourceFeedbackId() { return sourceFeedbackId; }
    public void setSourceFeedbackId(String sourceFeedbackId) { this.sourceFeedbackId = sourceFeedbackId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAssignedOwner() { return assignedOwner; }
    public void setAssignedOwner(String assignedOwner) { this.assignedOwner = assignedOwner; }
    public List<Map<String, Object>> getChangeHistory() { return changeHistory; }
    public void setChangeHistory(List<Map<String, Object>> changeHistory) { this.changeHistory = changeHistory; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
