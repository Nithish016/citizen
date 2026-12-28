package com.groundtruth.repository;

import com.groundtruth.model.City;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CityRepository extends JpaRepository<City, String> {
    Optional<City> findByCityId(String cityId);
}
