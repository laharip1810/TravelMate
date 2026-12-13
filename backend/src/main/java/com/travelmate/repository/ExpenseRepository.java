package com.travelmate.repository;

import com.travelmate.entity.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {
    @Query("select distinct e from Expense e join fetch e.paidBy left join fetch e.splits s left join fetch s.user "
            + "where e.trip.id = :tripId order by e.expenseDate desc, e.id desc")
    List<Expense> findByTripIdWithSplits(@Param("tripId") Long tripId);

    Optional<Expense> findFirstByBookingRecordId(Long bookingRecordId);

    @Query("select coalesce(sum(e.amountInTripCurrency), 0) from Expense e where e.trip.id = :tripId")
    java.math.BigDecimal sumByTrip(@Param("tripId") Long tripId);

    @Query("select e from Expense e join fetch e.trip join fetch e.paidBy where e.trip.id in :tripIds order by e.createdAt desc")
    List<Expense> findRecentForTrips(@Param("tripIds") java.util.Collection<Long> tripIds,
                                     org.springframework.data.domain.Pageable pageable);
}
