package com.travelmate.service;

import com.travelmate.entity.Trip;
import com.travelmate.entity.TripMember;
import com.travelmate.entity.enums.MemberRole;
import com.travelmate.exception.ForbiddenException;
import com.travelmate.exception.NotFoundException;
import com.travelmate.repository.TripMemberRepository;
import com.travelmate.repository.TripRepository;
import com.travelmate.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** Centralised, backend-enforced trip permissions: OWNER > MEMBER (edit) > VIEWER (read). Admins can read. */
@Service
@RequiredArgsConstructor
public class TripAccessService {
    private final TripRepository tripRepository;
    private final TripMemberRepository memberRepository;

    @Transactional(readOnly = true)
    public Optional<MemberRole> roleOf(Long tripId, Long userId) {
        return memberRepository.findByTripIdAndUserId(tripId, userId).map(TripMember::getRole);
    }

    public Trip getTrip(Long tripId) {
        return tripRepository.findById(tripId).orElseThrow(() -> NotFoundException.of("Trip", tripId));
    }

    @Transactional(readOnly = true)
    public Trip requireView(Long tripId, UserPrincipal user) {
        Trip trip = getTrip(tripId);
        if (user.isAdmin() || roleOf(tripId, user.getId()).isPresent()) {
            return trip;
        }
        // Hide existence of private trips from non-members
        throw NotFoundException.of("Trip", tripId);
    }

    @Transactional(readOnly = true)
    public Trip requireEdit(Long tripId, UserPrincipal user) {
        Trip trip = getTrip(tripId);
        MemberRole role = roleOf(tripId, user.getId()).orElseThrow(() -> NotFoundException.of("Trip", tripId));
        if (role == MemberRole.VIEWER) {
            throw new ForbiddenException("Viewers cannot modify this trip");
        }
        return trip;
    }

    @Transactional(readOnly = true)
    public Trip requireOwner(Long tripId, UserPrincipal user) {
        Trip trip = getTrip(tripId);
        MemberRole role = roleOf(tripId, user.getId()).orElseThrow(() -> NotFoundException.of("Trip", tripId));
        if (role != MemberRole.OWNER) {
            throw new ForbiddenException("Only the trip owner can perform this action");
        }
        return trip;
    }

    public boolean isMember(Long tripId, Long userId) {
        return memberRepository.existsByTripIdAndUserId(tripId, userId);
    }
}
