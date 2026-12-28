package com.groundtruth.repository;

import com.groundtruth.model.Ward;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WardRepository extends JpaRepository<Ward, String> {
    List<Ward> findByCityId(String cityId);
    Optional<Ward> findByCityIdAndCode(String cityId, String code);
}
