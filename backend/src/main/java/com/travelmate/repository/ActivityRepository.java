package com.travelmate.repository;

import com.travelmate.entity.Activity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ActivityRepository extends JpaRepository<Activity, Long>, JpaSpecificationExecutor<Activity> {
    @Override
    @EntityGraph(attributePaths = {"destination", "destination.state", "attraction"})
    Page<Activity> findAll(Specification<Activity> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"destination", "destination.state", "attraction"})
    List<Activity> findByDestinationIdOrderByNameAsc(Long destinationId);

    @EntityGraph(attributePaths = {"destination", "destination.state", "attraction"})
    @Query("select a from Activity a")
    List<Activity> findAllWithDestination();
}
