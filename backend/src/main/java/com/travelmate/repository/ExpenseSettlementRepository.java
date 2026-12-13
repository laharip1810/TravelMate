package com.travelmate.repository;

import com.travelmate.entity.ExpenseSettlement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ExpenseSettlementRepository extends JpaRepository<ExpenseSettlement, Long> {
    @Query("select s from ExpenseSettlement s join fetch s.fromUser join fetch s.toUser where s.trip.id = :tripId order by s.settledAt desc")
    List<ExpenseSettlement> findByTripId(@Param("tripId") Long tripId);
}
