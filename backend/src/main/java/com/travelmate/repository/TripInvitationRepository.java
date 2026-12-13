package com.travelmate.repository;

import com.travelmate.entity.TripInvitation;
import com.travelmate.entity.enums.InvitationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TripInvitationRepository extends JpaRepository<TripInvitation, Long> {
    List<TripInvitation> findByTripIdOrderByCreatedAtDesc(Long tripId);

    @Query("select i from TripInvitation i join fetch i.trip join fetch i.invitedBy "
            + "where lower(i.invitedEmail) = lower(:email) and i.status = :status order by i.createdAt desc")
    List<TripInvitation> findForEmail(@Param("email") String email, @Param("status") InvitationStatus status);

    boolean existsByTripIdAndInvitedEmailIgnoreCaseAndStatus(Long tripId, String email, InvitationStatus status);
}
