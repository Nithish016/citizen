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

@Entity
@Table(name = "pilot_campaigns", indexes = {
        @Index(name = "idx_pilot_campaigns_city", columnList = "city_id, created_at")
})
public class PilotCampaign {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(name = "city_id", length = 64)
    private String cityId;

    private String name;
    @Column(columnDefinition = "text")
    private String description;
    private Instant startDate;
    private Instant endDate;
    private boolean registrationOpen = true;
    private boolean active = true;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> participatingWardIds = new ArrayList<>();
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> invitedEmails = new ArrayList<>();
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> assignedReviewerEmails = new ArrayList<>();

    private String createdBy;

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
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Instant getStartDate() { return startDate; }
    public void setStartDate(Instant startDate) { this.startDate = startDate; }
    public Instant getEndDate() { return endDate; }
    public void setEndDate(Instant endDate) { this.endDate = endDate; }
    public boolean isRegistrationOpen() { return registrationOpen; }
    public void setRegistrationOpen(boolean registrationOpen) { this.registrationOpen = registrationOpen; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public List<String> getParticipatingWardIds() { return participatingWardIds; }
    public void setParticipatingWardIds(List<String> participatingWardIds) { this.participatingWardIds = participatingWardIds; }
    public List<String> getInvitedEmails() { return invitedEmails; }
    public void setInvitedEmails(List<String> invitedEmails) { this.invitedEmails = invitedEmails; }
    public List<String> getAssignedReviewerEmails() { return assignedReviewerEmails; }
    public void setAssignedReviewerEmails(List<String> assignedReviewerEmails) { this.assignedReviewerEmails = assignedReviewerEmails; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
