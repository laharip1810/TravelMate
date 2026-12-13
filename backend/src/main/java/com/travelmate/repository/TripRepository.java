package com.travelmate.repository;

import com.travelmate.entity.Trip;
import com.travelmate.entity.enums.TripStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface TripRepository extends JpaRepository<Trip, Long> {

    /** Trips where the user is a member (owners are always members). */
    @Query("select t from Trip t join TripMember m on m.trip = t "
            + "left join fetch t.destination "
            + "where m.user.id = :userId and (:includeArchived = true or t.archived = false) "
            + "order by t.startDate desc")
    List<Trip> findAccessibleByUser(@Param("userId") Long userId, @Param("includeArchived") boolean includeArchived);

    long countByStatus(TripStatus status);

    List<Trip> findByStatusIn(Collection<TripStatus> statuses);

    @Query("select t from Trip t where t.archived = false and t.status in :statuses and t.startDate = :date")
    List<Trip> findStartingOn(@Param("date") LocalDate date, @Param("statuses") Collection<TripStatus> statuses);

    @Query("select t.destinationName, count(t) from Trip t group by t.destinationName order by count(t) desc")
    List<Object[]> countByDestination();
}
