package com.travelmate.service;

import com.travelmate.dto.TripDtos.TripDto;
import com.travelmate.dto.TripDtos.TripRequest;
import com.travelmate.entity.Trip;
import com.travelmate.entity.enums.TripStatus;
import com.travelmate.security.UserPrincipal;

import java.util.List;

public interface TripService {
    List<TripDto> list(UserPrincipal user, TripStatus status, boolean includeArchived);

    TripDto get(Long id, UserPrincipal user);

    TripDto create(TripRequest request, UserPrincipal user);

    TripDto update(Long id, TripRequest request, UserPrincipal user);

    TripDto updateStatus(Long id, TripStatus status, UserPrincipal user);

    TripDto setArchived(Long id, boolean archived, UserPrincipal user);

    void delete(Long id, UserPrincipal user);

    TripDto duplicate(Long id, UserPrincipal user);

    TripDto toDto(Trip trip, Long viewerId);

    int refreshStatuses();
}
