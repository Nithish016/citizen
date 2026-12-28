package com.groundtruth.model;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;

@Entity
@Table(name = "wards",
        uniqueConstraints = @UniqueConstraint(name = "uq_wards_city_code", columnNames = {"city_id", "code"}),
        indexes = @Index(name = "idx_wards_city_id", columnList = "city_id"))
public class Ward {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 64)
    private String id;

    @Column(name = "city_id", nullable = false, length = 64)
    private String cityId;

    @Column(nullable = false, length = 64)
    private String code;
    private String name;
    private String zone;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "x", column = @Column(name = "center_lng")),
            @AttributeOverride(name = "y", column = @Column(name = "center_lat"))
    })
    private GeoJsonPoint center;

    /**
     * Optional verified GeoJSON Polygon/MultiPolygon boundary provided by city administrators.
     * Never invented or populated from unverified sources.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "boundary_geo_json")
    private Map<String, Object> boundaryGeoJson;

    @Column(columnDefinition = "text")
    private String boundarySource;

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

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getZone() {
        return zone;
    }

    public void setZone(String zone) {
        this.zone = zone;
    }

    public GeoJsonPoint getCenter() {
        return center;
    }

    public void setCenter(GeoJsonPoint center) {
        this.center = center;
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

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
