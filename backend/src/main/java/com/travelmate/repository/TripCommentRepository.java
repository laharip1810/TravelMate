package com.travelmate.repository;

import com.travelmate.entity.TripComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TripCommentRepository extends JpaRepository<TripComment, Long> {
    @Query("select c from TripComment c join fetch c.user left join fetch c.activity where c.trip.id = :tripId order by c.createdAt desc")
    List<TripComment> findByTripId(@Param("tripId") Long tripId);
}
