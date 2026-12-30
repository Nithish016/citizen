package com.groundtruth.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.groundtruth.config.AppProperties;
import com.groundtruth.exception.AiProviderUnavailableException;
import com.groundtruth.model.City;
import com.groundtruth.repository.CityRepository;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class GeocodingService {

    // Nominatim's public service policy requires a maximum of one request per
    // second. Cache repeated searches and serialize outbound requests per instance.
    private static final Map<String, List<Map<String, Object>>> GEOCODING_CACHE = new ConcurrentHashMap<>();
    private static long lastNominatimRequestAt = 0L;

    private final AppProperties appProperties;
    private final CityRepository cityRepository;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public GeocodingService(AppProperties appProperties,
                            CityRepository cityRepository,
                            ObjectMapper objectMapper) {
        this.appProperties = appProperties;
        this.cityRepository = cityRepository;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public Map<String, Object> searchLocation(String query, String cityId) {
        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Search query 'q' is required.");
        }
        AppProperties.MapConfig mapCfg = appProperties.getMap();
        if (mapCfg.getGeocodingProvider() == null
                || "none".equalsIgnoreCase(mapCfg.getGeocodingProvider())
                || mapCfg.getGeocodingUrl() == null
                || mapCfg.getGeocodingUrl().isBlank()) {
            throw new AiProviderUnavailableException(
                    "Geocoding provider is not configured. Configure MAP_GEOCODING_PROVIDER and MAP_GEOCODING_URL (compliant OSM/MapTiler/LocationIQ endpoint) or use map click/GPS.");
        }

        City city = cityId != null && !cityId.isBlank()
                ? cityRepository.findByCityId(cityId).orElse(null)
                : null;
        String scopedQuery = city != null ? query.trim() + ", " + city.getName() + ", India" : query.trim();
        String cacheKey = scopedQuery.toLowerCase(java.util.Locale.ROOT);
        List<Map<String, Object>> cached = GEOCODING_CACHE.get(cacheKey);
        if (cached != null) {
            return Map.of("provider", mapCfg.getGeocodingProvider(), "query", scopedQuery, "results", cached);
        }

        try {
            if ("nominatim".equalsIgnoreCase(mapCfg.getGeocodingProvider())) {
                waitForNominatimRateLimit();
            }
            String baseUrl = mapCfg.getGeocodingUrl();
            String sep = baseUrl.contains("?") ? "&" : "?";
            StringBuilder urlBuilder = new StringBuilder(baseUrl)
                    .append(sep).append("q=").append(URLEncoder.encode(scopedQuery, StandardCharsets.UTF_8))
                    .append("&format=json&limit=5");
            if (mapCfg.getGeocodingApiKey() != null && !mapCfg.getGeocodingApiKey().isBlank()) {
                urlBuilder.append("&key=").append(URLEncoder.encode(mapCfg.getGeocodingApiKey(), StandardCharsets.UTF_8));
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(urlBuilder.toString()))
                    .timeout(Duration.ofSeconds(8))
                    .header("User-Agent", "GroundTruthAI/1.0")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new AiProviderUnavailableException("Geocoding service returned HTTP " + response.statusCode());
            }

            JsonNode root = objectMapper.readTree(response.body());
            List<Map<String, Object>> results = new ArrayList<>();
            if (root.isArray()) {
                for (JsonNode item : root) {
                    double lat = item.path("lat").asDouble(Double.NaN);
                    double lng = item.path("lon").asDouble(item.path("lng").asDouble(Double.NaN));
                    if (!Double.isNaN(lat) && !Double.isNaN(lng)) {
                        results.add(Map.of(
                                "displayName", item.path("display_name").asText(scopedQuery),
                                "latitude", lat,
                                "longitude", lng
                        ));
                    }
                }
            }
            if (GEOCODING_CACHE.size() >= 500) {
                GEOCODING_CACHE.clear();
            }
            GEOCODING_CACHE.put(cacheKey, List.copyOf(results));
            return Map.of(
                    "provider", mapCfg.getGeocodingProvider(),
                    "query", scopedQuery,
                    "results", results
            );
        } catch (AiProviderUnavailableException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiProviderUnavailableException("Geocoding request failed: " + ex.getMessage());
        }
    }

    private static synchronized void waitForNominatimRateLimit() throws InterruptedException {
        long now = System.currentTimeMillis();
        long waitMs = 1100L - (now - lastNominatimRequestAt);
        if (waitMs > 0) {
            Thread.sleep(waitMs);
        }
        lastNominatimRequestAt = System.currentTimeMillis();
    }
}
