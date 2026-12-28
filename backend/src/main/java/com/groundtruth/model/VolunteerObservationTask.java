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

import java.time.Instant;

@Entity
@Table(name = "volunteer_tasks", indexes = {
        @Index(name = "idx_volunteer_tasks_city", columnList = "city_id, created_at")
})
public class VolunteerObservationTask {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(name = "city_id", length = 64)
    private String cityId;

    @Column(length = 64)
    private String wardId;
    @Column(length = 64)
    private String incidentId;
    private String title;
    @Column(columnDefinition = "text")
    private String description;
    @Column(length = 64)
    private String assignedVolunteerId;
    @Column(length = 64, nullable = false)
    private String status = "OPEN"; // OPEN | CLAIMED | COMPLETED
    @Column(columnDefinition = "text")
    private String observationNote;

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
    public String getWardId() { return wardId; }
    public void setWardId(String wardId) { this.wardId = wardId; }
    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String incidentId) { this.incidentId = incidentId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getAssignedVolunteerId() { return assignedVolunteerId; }
    public void setAssignedVolunteerId(String assignedVolunteerId) { this.assignedVolunteerId = assignedVolunteerId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getObservationNote() { return observationNote; }
    public void setObservationNote(String observationNote) { this.observationNote = observationNote; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
