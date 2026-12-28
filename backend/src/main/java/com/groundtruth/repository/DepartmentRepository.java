package com.groundtruth.repository;

import com.groundtruth.model.Department;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DepartmentRepository extends JpaRepository<Department, String> {
    List<Department> findByCityIdOrderByNameAsc(String cityId);
    Optional<Department> findByCityIdAndCode(String cityId, String code);
}
