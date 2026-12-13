package com.travelmate.repository;

import com.travelmate.entity.District;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DistrictRepository extends JpaRepository<District, Long> {
    List<District> findByStateIdOrderByNameAsc(Long stateId);

    Optional<District> findByStateIdAndNameIgnoreCase(Long stateId, String name);
}
