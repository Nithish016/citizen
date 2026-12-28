package com.groundtruth.config;

import com.groundtruth.model.City;
import com.groundtruth.model.GeoJsonPoint;
import com.groundtruth.model.IssueCategory;
import com.groundtruth.repository.CityRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class CityBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CityBootstrapRunner.class);

    private final CityRepository cityRepository;
    private final Environment environment;

    public CityBootstrapRunner(CityRepository cityRepository, Environment environment) {
        this.cityRepository = cityRepository;
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        String dbUrl = environment.getProperty("app.db-url-provided", "");
        String appEnv = environment.getProperty("app.env", "dev");
        if (dbUrl.isBlank() && ("prod".equalsIgnoreCase(appEnv) || "staging".equalsIgnoreCase(appEnv))) {
            return;
        }
        try {
            List<City> defaults = buildDefaultIndianCities();
            for (City c : defaults) {
                if (cityRepository.findByCityId(c.getCityId()).isEmpty()) {
                    cityRepository.save(c);
                    log.info("Registered multi-city profile: {} ({})", c.getName(), c.getCityId());
                }
            }
        } catch (Exception ex) {
            log.warn("Skipping city bootstrap: {}", ex.getMessage());
        }
    }

    public static List<City> buildDefaultIndianCities() {
        return List.of(
                city("hyd-in", "Hyderabad", "Telangana", "HYD", 17.3850, 78.4867,
                        List.of("en", "te", "hi"), true, List.of(78.20, 17.20, 78.70, 17.60)),
                city("blr-in", "Bengaluru", "Karnataka", "BLR", 12.9716, 77.5946,
                        List.of("en", "kn", "hi"), false, List.of(77.38, 12.80, 77.80, 13.15)),
                city("che-in", "Chennai", "Tamil Nadu", "CHE", 13.0827, 80.2707,
                        List.of("en", "ta"), false, List.of(80.10, 12.90, 80.35, 13.25)),
                city("mum-in", "Mumbai", "Maharashtra", "MUM", 19.0760, 72.8777,
                        List.of("en", "mr", "hi"), false, List.of(72.75, 18.88, 73.02, 19.30)),
                city("del-in", "Delhi", "Delhi NCR", "DEL", 28.6139, 77.2090,
                        List.of("en", "hi"), false, List.of(76.85, 28.40, 77.38, 28.88)),
                city("pun-in", "Pune", "Maharashtra", "PUN", 18.5204, 73.8567,
                        List.of("en", "mr", "hi"), false, List.of(73.70, 18.40, 74.02, 18.65))
        );
    }

    private static City city(String id,
                             String name,
                             String state,
                             String prefix,
                             double lat,
                             double lng,
                             List<String> langs,
                             boolean pilotActive,
                             List<Double> bbox) {
        City c = new City();
        c.setCityId(id);
        c.setName(name);
        c.setState(state);
        c.setCountry("India");
        c.setIncidentPrefix(prefix);
        c.setDefaultLanguage("en");
        c.setSupportedLanguages(new ArrayList<>(langs));
        c.setEnabledCategories(new ArrayList<>(List.of(IssueCategory.values())));
        c.setCenter(new GeoJsonPoint(lng, lat));
        c.setBoundingBox(new ArrayList<>(bbox));
        c.setDefaultZoom(12);
        c.setRetentionDays(365);
        c.setPilotActive(pilotActive);
        c.setActive(true);
        return c;
    }
}
