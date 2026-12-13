package com.travelmate.repository;

import com.travelmate.entity.BookingRecord;
import com.travelmate.entity.enums.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface BookingRecordRepository extends JpaRepository<BookingRecord, Long> {
    @Query("select b from BookingRecord b left join fetch b.trip left join fetch b.hotel where b.user.id = :userId "
            + "order by b.startAt desc nulls last, b.id desc")
    List<BookingRecord> findForUser(@Param("userId") Long userId);

    @Query("select b from BookingRecord b left join fetch b.hotel join fetch b.user where b.trip.id = :tripId "
            + "order by b.startAt asc nulls last, b.id asc")
    List<BookingRecord> findForTrip(@Param("tripId") Long tripId);

    @Query("select b from BookingRecord b join fetch b.user where b.status = :status and b.startAt between :from and :to")
    List<BookingRecord> findStartingBetween(@Param("status") BookingStatus status, @Param("from") LocalDateTime from,
                                            @Param("to") LocalDateTime to);

    long countByStatus(BookingStatus status);
}
