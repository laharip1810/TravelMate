package com.travelmate.repository;

import com.travelmate.entity.Hotel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface HotelRepository extends JpaRepository<Hotel, Long>, JpaSpecificationExecutor<Hotel> {
    @Override
    @EntityGraph(attributePaths = {"destination", "destination.state"})
    Page<Hotel> findAll(Specification<Hotel> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"destination", "destination.state"})
    List<Hotel> findByDestinationIdAndActiveTrueOrderByNameAsc(Long destinationId);
}
