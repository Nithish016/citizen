package com.groundtruth.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Embeddable;

import java.util.List;
import java.util.Objects;

/**
 * GeoJSON Point embeddable stored in PostgreSQL as (lng, lat) DOUBLE PRECISION columns
 * while preserving the GeoJSON JSON contract: {"type":"Point","coordinates":[lng,lat],"x":lng,"y":lat}.
 */
@Embeddable
@JsonIgnoreProperties(ignoreUnknown = true)
public class GeoJsonPoint {

    private Double x;
    private Double y;

    public GeoJsonPoint() {
    }

    public GeoJsonPoint(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public String getType() {
        return "Point";
    }

    public List<Double> getCoordinates() {
        return List.of(getX(), getY());
    }

    public double getX() {
        return x != null ? x : 0.0;
    }

    public void setX(Double x) {
        this.x = x;
    }

    public double getY() {
        return y != null ? y : 0.0;
    }

    public void setY(Double y) {
        this.y = y;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GeoJsonPoint that)) return false;
        return Objects.equals(x, that.x) && Objects.equals(y, that.y);
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y);
    }
}
