package com.travelmate.repository;

import com.travelmate.entity.TransportOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TransportOptionRepository extends JpaRepository<TransportOption, Long> {
    List<TransportOption> findByActiveTrueOrderByTransportTypeAscNameAsc();

    boolean existsByNameIgnoreCase(String name);
}
