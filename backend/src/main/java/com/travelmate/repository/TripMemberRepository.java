package com.travelmate.repository;

import com.travelmate.entity.TripMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TripMemberRepository extends JpaRepository<TripMember, Long> {
    Optional<TripMember> findByTripIdAndUserId(Long tripId, Long userId);

    boolean existsByTripIdAndUserId(Long tripId, Long userId);

    @Query("select m from TripMember m join fetch m.user where m.trip.id = :tripId order by m.joinedAt")
    List<TripMember> findByTripIdWithUser(@Param("tripId") Long tripId);

    long countByTripId(Long tripId);
}
