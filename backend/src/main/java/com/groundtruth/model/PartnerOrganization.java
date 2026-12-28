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
@Table(name = "partner_organizations", indexes = {
        @Index(name = "idx_partner_org_city", columnList = "city_id, created_at"),
        @Index(name = "idx_partner_org_owner", columnList = "owner_user_id")
})
public class PartnerOrganization {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(name = "city_id", length = 64)
    private String cityId;

    private String name;
    /**
     * COMMUNITY_ORG | RWA | NGO | EDUCATIONAL_INSTITUTION | AUTHORIZED_MUNICIPAL | CIVIC_VOLUNTEER_GROUP
     */
    @Column(length = 64)
    private String partnerType;
    @Column(columnDefinition = "text")
    private String description;
    private String contactEmail;
    @Column(length = 500)
    private String website;

    @Column(name = "owner_user_id", length = 64)
    private String ownerUserId;

    @Column(length = 64, nullable = false)
    private String approvalStatus = "PENDING"; // PENDING | APPROVED | REJECTED | SUSPENDED
    private String approvedBy;
    private Instant approvedAt;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> permissions = new ArrayList<>();
    @Column(length = 64, nullable = false)
    private String planTier = "COMMUNITY"; // COMMUNITY | ORGANIZATION | ENTERPRISE
    @Column(length = 64, nullable = false)
    private String subscriptionStatus = "INACTIVE_UNCONFIGURED";
    private int monthlyApiQuota = 500;
    private int currentApiUsage = 0;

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
    public String getCityId() { return cityId; }
    public void setCityId(String cityId) { this.cityId = cityId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPartnerType() { return partnerType; }
    public void setPartnerType(String partnerType) { this.partnerType = partnerType; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }
    public String getWebsite() { return website; }
    public void setWebsite(String website) { this.website = website; }
    public String getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(String ownerUserId) { this.ownerUserId = ownerUserId; }
    public String getApprovalStatus() { return approvalStatus; }
    public void setApprovalStatus(String approvalStatus) { this.approvalStatus = approvalStatus; }
    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }
    public Instant getApprovedAt() { return approvedAt; }
    public void setApprovedAt(Instant approvedAt) { this.approvedAt = approvedAt; }
    public List<String> getPermissions() { return permissions; }
    public void setPermissions(List<String> permissions) { this.permissions = permissions; }
    public String getPlanTier() { return planTier; }
    public void setPlanTier(String planTier) { this.planTier = planTier; }
    public String getSubscriptionStatus() { return subscriptionStatus; }
    public void setSubscriptionStatus(String subscriptionStatus) { this.subscriptionStatus = subscriptionStatus; }
    public int getMonthlyApiQuota() { return monthlyApiQuota; }
    public void setMonthlyApiQuota(int monthlyApiQuota) { this.monthlyApiQuota = monthlyApiQuota; }
    public int getCurrentApiUsage() { return currentApiUsage; }
    public void setCurrentApiUsage(int currentApiUsage) { this.currentApiUsage = currentApiUsage; }
    public List<Map<String, Object>> getActivityHistory() { return activityHistory; }
    public void setActivityHistory(List<Map<String, Object>> activityHistory) { this.activityHistory = activityHistory; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
