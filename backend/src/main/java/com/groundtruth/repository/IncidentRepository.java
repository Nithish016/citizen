package com.groundtruth.repository;

import com.groundtruth.model.Incident;
import com.groundtruth.model.IncidentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface IncidentRepository extends JpaRepository<Incident, String> {
    Optional<Incident> findByIncidentCode(String incidentCode);
    List<Incident> findByCityIdOrderByCreatedAtDesc(String cityId);
    List<Incident> findByCityIdAndStatus(String cityId, IncidentStatus status);

    default List<Incident> findNearby(String cityId, double lat, double lng, double radiusMeters) {
        double safeRadius = Math.max(1.0, radiusMeters);
        double latDelta = safeRadius / 111000.0;
        double lngDelta = safeRadius / (111000.0 * Math.max(0.1, Math.cos(Math.toRadians(lat))));
        return findNearbyInBounds(
                cityId, lat, lng, safeRadius,
                lat - latDelta, lat + latDelta,
                lng - lngDelta, lng + lngDelta);
    }

    @Query(value = """
            SELECT * FROM incidents
            WHERE city_id = :cityId
              AND merged_into_incident_id IS NULL
              AND location_lat IS NOT NULL
              AND location_lng IS NOT NULL
              AND location_lat BETWEEN :minLat AND :maxLat
              AND location_lng BETWEEN :minLng AND :maxLng
              AND (6371000.0 * ACOS(LEAST(1.0, GREATEST(-1.0,
                    SIN(RADIANS(:lat)) * SIN(RADIANS(location_lat))
                  + COS(RADIANS(:lat)) * COS(RADIANS(location_lat)) * COS(RADIANS(location_lng) - RADIANS(:lng))
              )))) <= :radiusMeters
            ORDER BY created_at DESC
            """, nativeQuery = true)
    List<Incident> findNearbyInBounds(
            @Param("cityId") String cityId,
            @Param("lat") double lat,
            @Param("lng") double lng,
            @Param("radiusMeters") double radiusMeters,
            @Param("minLat") double minLat,
            @Param("maxLat") double maxLat,
            @Param("minLng") double minLng,
            @Param("maxLng") double maxLng);
}
