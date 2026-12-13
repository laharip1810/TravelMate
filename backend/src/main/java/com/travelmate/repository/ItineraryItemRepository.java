package com.travelmate.repository;

import com.travelmate.entity.ItineraryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ItineraryItemRepository extends JpaRepository<ItineraryItem, Long> {
    @Query("select i from ItineraryItem i left join fetch i.activity where i.trip.id = :tripId order by i.dayNumber, i.sortOrder, i.startTime")
    List<ItineraryItem> findByTripIdOrdered(@Param("tripId") Long tripId);

    List<ItineraryItem> findByTripIdAndDayNumberOrderBySortOrderAsc(Long tripId, int dayNumber);

    @Query("select i from ItineraryItem i join fetch i.trip where i.itemDate = :date and i.completed = false")
    List<ItineraryItem> findByDate(@Param("date") LocalDate date);

    long countByTripId(Long tripId);
}
