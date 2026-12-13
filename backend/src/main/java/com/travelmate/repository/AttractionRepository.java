package com.travelmate.repository;

import com.travelmate.entity.Attraction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AttractionRepository extends JpaRepository<Attraction, Long> {
    List<Attraction> findByDestinationIdOrderBySortOrderAsc(Long destinationId);

    Optional<Attraction> findByDestinationIdAndNameIgnoreCase(Long destinationId, String name);

    long countByDestinationId(Long destinationId);
}
