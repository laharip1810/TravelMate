package com.travelmate.repository;

import com.travelmate.entity.TripBudgetAllocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TripBudgetAllocationRepository extends JpaRepository<TripBudgetAllocation, Long> {
    List<TripBudgetAllocation> findByTripId(Long tripId);

    void deleteByTripId(Long tripId);
}
