package com.groundtruth.controller;

import com.groundtruth.service.GeocodingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/maps")
public class GeocodingController {

    private final GeocodingService geocodingService;

    public GeocodingController(GeocodingService geocodingService) {
        this.geocodingService = geocodingService;
    }

    @GetMapping("/geocode")
    public ResponseEntity<Map<String, Object>> geocode(
            @RequestParam("q") String query,
            @RequestParam(value = "cityId", required = false) String cityId) {
        return ResponseEntity.ok(geocodingService.searchLocation(query, cityId));
    }
}
