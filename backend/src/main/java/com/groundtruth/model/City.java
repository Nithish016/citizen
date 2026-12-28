package com.groundtruth.model;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "cities")
public class City {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(name = "city_id", nullable = false, unique = true, length = 64)
    private String cityId;

    private String name;
    private String state;
    @Column(length = 128)
    private String country;
    @Column(length = 32)
    private String incidentPrefix;
    @Column(length = 32, nullable = false)
    private String defaultLanguage = "en";

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> supportedLanguages = new ArrayList<>(List.of("en", "te"));

    @JdbcTypeCode(SqlTypes.JSON)
    private List<IssueCategory> enabledCategories = new ArrayList<>(List.of(IssueCategory.values()));

    private boolean pilotActive = true;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "x", column = @Column(name = "center_lng")),
            @AttributeOverride(name = "y", column = @Column(name = "center_lat"))
    })
    private GeoJsonPoint center;

    private int defaultZoom = 12;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<Double> boundingBox = new ArrayList<>(); // [minLng, minLat, maxLng, maxLat]

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "boundary_geo_json")
    private Map<String, Object> boundaryGeoJson; // Optional verified Polygon/MultiPolygon GeoJSON

    @Column(columnDefinition = "text")
    private String boundarySource; // Documented authoritative dataset source URL/reference

    @Column(columnDefinition = "text")
    private String reportingInstructions;

    private int retentionDays = 365;
    private boolean active = true;

    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getCityId() {
        return cityId;
    }

    public void setCityId(String cityId) {
        this.cityId = cityId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getIncidentPrefix() {
        return incidentPrefix;
    }

    public void setIncidentPrefix(String incidentPrefix) {
        this.incidentPrefix = incidentPrefix;
    }

    public String getDefaultLanguage() {
        return defaultLanguage;
    }

    public void setDefaultLanguage(String defaultLanguage) {
        this.defaultLanguage = defaultLanguage;
    }

    public List<String> getSupportedLanguages() {
        return supportedLanguages;
    }

    public void setSupportedLanguages(List<String> supportedLanguages) {
        this.supportedLanguages = supportedLanguages;
    }

    public List<IssueCategory> getEnabledCategories() {
        return enabledCategories;
    }

    public void setEnabledCategories(List<IssueCategory> enabledCategories) {
        this.enabledCategories = enabledCategories;
    }

    public boolean isPilotActive() {
        return pilotActive;
    }

    public void setPilotActive(boolean pilotActive) {
        this.pilotActive = pilotActive;
    }

    public GeoJsonPoint getCenter() {
        return center;
    }

    public void setCenter(GeoJsonPoint center) {
        this.center = center;
    }

    public int getDefaultZoom() {
        return defaultZoom;
    }

    public void setDefaultZoom(int defaultZoom) {
        this.defaultZoom = defaultZoom;
    }

    public List<Double> getBoundingBox() {
        return boundingBox;
    }

    public void setBoundingBox(List<Double> boundingBox) {
        this.boundingBox = boundingBox;
    }

    public Map<String, Object> getBoundaryGeoJson() {
        return boundaryGeoJson;
    }

    public void setBoundaryGeoJson(Map<String, Object> boundaryGeoJson) {
        this.boundaryGeoJson = boundaryGeoJson;
    }

    public String getBoundarySource() {
        return boundarySource;
    }

    public void setBoundarySource(String boundarySource) {
        this.boundarySource = boundarySource;
    }

    public String getReportingInstructions() {
        return reportingInstructions;
    }

    public void setReportingInstructions(String reportingInstructions) {
        this.reportingInstructions = reportingInstructions;
    }

    public int getRetentionDays() {
        return retentionDays;
    }

    public void setRetentionDays(int retentionDays) {
        this.retentionDays = retentionDays;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
