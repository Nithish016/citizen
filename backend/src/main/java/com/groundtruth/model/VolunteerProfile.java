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
@Table(name = "volunteer_profiles", indexes = {
        @Index(name = "idx_volunteer_profiles_city", columnList = "city_id, created_at")
})
public class VolunteerProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(name = "user_id", unique = true, length = 64)
    private String userId;

    @Column(name = "city_id", length = 64)
    private String cityId;

    @Column(length = 128)
    private String alias; // Public-safe alias without PII
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> preferredWardIds = new ArrayList<>();
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> interests = new ArrayList<>();
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> skills = new ArrayList<>();

    @Column(length = 64, nullable = false)
    private String status = "ACTIVE"; // ACTIVE | SUSPENDED
    @Column(columnDefinition = "text")
    private String suspensionReason;
    private int misconductReportCount = 0;
    private int contributionsCount = 0;
    @JdbcTypeCode(SqlTypes.JSON)
    private List<Map<String, Object>> activityHistory = new ArrayList<>();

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
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getCityId() { return cityId; }
    public void setCityId(String cityId) { this.cityId = cityId; }
    public String getAlias() { return alias; }
    public void setAlias(String alias) { this.alias = alias; }
    public List<String> getPreferredWardIds() { return preferredWardIds; }
    public void setPreferredWardIds(List<String> preferredWardIds) { this.preferredWardIds = preferredWardIds; }
    public List<String> getInterests() { return interests; }
    public void setInterests(List<String> interests) { this.interests = interests; }
    public List<String> getSkills() { return skills; }
    public void setSkills(List<String> skills) { this.skills = skills; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSuspensionReason() { return suspensionReason; }
    public void setSuspensionReason(String suspensionReason) { this.suspensionReason = suspensionReason; }
    public int getMisconductReportCount() { return misconductReportCount; }
    public void setMisconductReportCount(int misconductReportCount) { this.misconductReportCount = misconductReportCount; }
    public int getContributionsCount() { return contributionsCount; }
    public void setContributionsCount(int contributionsCount) { this.contributionsCount = contributionsCount; }
    public List<Map<String, Object>> getActivityHistory() { return activityHistory; }
    public void setActivityHistory(List<Map<String, Object>> activityHistory) { this.activityHistory = activityHistory; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
