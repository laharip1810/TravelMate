package com.travelmate.service.impl;

import com.travelmate.dto.TripDtos.TripDto;
import com.travelmate.dto.TripDtos.TripRequest;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.MemberRole;
import com.travelmate.entity.enums.TripStatus;
import com.travelmate.entity.enums.TripVisibility;
import com.travelmate.exception.BadRequestException;
import com.travelmate.exception.NotFoundException;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.*;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.CurrencyService;
import com.travelmate.service.TripAccessService;
import com.travelmate.service.TripService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TripServiceImpl implements TripService {
    public static final int MAX_TRIP_DAYS = 90;

    private final TripRepository tripRepository;
    private final TripMemberRepository memberRepository;
    private final DestinationRepository destinationRepository;
    private final UserRepository userRepository;
    private final ItineraryItemRepository itineraryRepository;
    private final TripBudgetAllocationRepository allocationRepository;
    private final ExpenseRepository expenseRepository;
    private final TripAccessService access;
    private final CurrencyService currencyService;

    @Override
    @Transactional(readOnly = true)
    public List<TripDto> list(UserPrincipal user, TripStatus status, boolean includeArchived) {
        return tripRepository.findAccessibleByUser(user.getId(), includeArchived).stream()
                .filter(t -> status == null || t.getStatus() == status)
                .map(t -> toDto(t, user.getId())).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TripDto get(Long id, UserPrincipal user) {
        return toDto(access.requireView(id, user), user.getId());
    }

    @Override
    @Transactional
    public TripDto create(TripRequest req, UserPrincipal user) {
        validate(req);
        Trip trip = new Trip();
        trip.setOwner(userRepository.getReferenceById(user.getId()));
        apply(trip, req);
        if (req.status() == null) {
            trip.setStatus(TripStatus.PLANNING);
        }
        tripRepository.save(trip);
        memberRepository.save(new TripMember(trip, trip.getOwner(), MemberRole.OWNER));
        return toDto(trip, user.getId());
    }

    @Override
    @Transactional
    public TripDto update(Long id, TripRequest req, UserPrincipal user) {
        Trip trip = access.requireEdit(id, user);
        validate(req);
        int newDays = (int) ChronoUnit.DAYS.between(req.startDate(), req.endDate()) + 1;
        List<ItineraryItem> items = itineraryRepository.findByTripIdOrdered(id);
        for (ItineraryItem i : items) {
            if (i.getDayNumber() > newDays) {
                throw new BadRequestException("ITINERARY_OUT_OF_RANGE", "Day " + i.getDayNumber()
                        + " has activities. Move or delete them before shortening the trip to " + newDays + " days.");
            }
        }
        apply(trip, req);
        for (ItineraryItem i : items) {
            i.setItemDate(req.startDate().plusDays(i.getDayNumber() - 1L));
        }
        return toDto(trip, user.getId());
    }

    @Override
    @Transactional
    public TripDto updateStatus(Long id, TripStatus status, UserPrincipal user) {
        Trip trip = access.requireEdit(id, user);
        trip.setStatus(status);
        return toDto(trip, user.getId());
    }

    @Override
    @Transactional
    public TripDto setArchived(Long id, boolean archived, UserPrincipal user) {
        Trip trip = access.requireOwner(id, user);
        trip.setArchived(archived);
        return toDto(trip, user.getId());
    }

    @Override
    @Transactional
    public void delete(Long id, UserPrincipal user) {
        Trip trip = access.requireOwner(id, user);
        tripRepository.delete(trip);
    }

    @Override
    @Transactional
    public TripDto duplicate(Long id, UserPrincipal user) {
        Trip src = access.requireView(id, user);
        Trip copy = new Trip();
        copy.setOwner(userRepository.getReferenceById(user.getId()));
        copy.setName(truncate(src.getName() + " (Copy)", 160));
        copy.setDestination(src.getDestination());
        copy.setDestinationName(src.getDestinationName());
        copy.setStartDate(src.getStartDate());
        copy.setEndDate(src.getEndDate());
        copy.setTravellerCount(src.getTravellerCount());
        copy.setTotalBudget(src.getTotalBudget());
        copy.setCurrency(src.getCurrency());
        copy.setTravelStyle(src.getTravelStyle());
        copy.setInterests(new ArrayList<>(src.getInterests()));
        copy.setNotes(src.getNotes());
        copy.setVisibility(TripVisibility.PRIVATE);
        copy.setStatus(TripStatus.PLANNING);
        copy.setCoverImage(src.getCoverImage());
        tripRepository.save(copy);
        memberRepository.save(new TripMember(copy, copy.getOwner(), MemberRole.OWNER));

        for (ItineraryItem i : itineraryRepository.findByTripIdOrdered(id)) {
            ItineraryItem c = new ItineraryItem();
            c.setTrip(copy);
            c.setDayNumber(i.getDayNumber());
            c.setItemDate(i.getItemDate());
            c.setSortOrder(i.getSortOrder());
            c.setTitle(i.getTitle());
            c.setDescription(i.getDescription());
            c.setActivity(i.getActivity());
            c.setLocationName(i.getLocationName());
            c.setLatitude(i.getLatitude());
            c.setLongitude(i.getLongitude());
            c.setStartTime(i.getStartTime());
            c.setEndTime(i.getEndTime());
            c.setEstimatedCost(i.getEstimatedCost());
            c.setCurrency(i.getCurrency());
            c.setNotes(i.getNotes());
            c.setCreatedBy(copy.getOwner());
            itineraryRepository.save(c);
        }
        for (TripBudgetAllocation a : allocationRepository.findByTripId(id)) {
            TripBudgetAllocation c = new TripBudgetAllocation();
            c.setTrip(copy);
            c.setCategory(a.getCategory());
            c.setAmount(a.getAmount());
            allocationRepository.save(c);
        }
        return toDto(copy, user.getId());
    }

    @Override
    public TripDto toDto(Trip trip, Long viewerId) {
        MemberRole role = memberRepository.findByTripIdAndUserId(trip.getId(), viewerId)
                .map(TripMember::getRole).orElse(null);
        return DtoMapper.toTripDto(trip, role, memberRepository.countByTripId(trip.getId()),
                expenseRepository.sumByTrip(trip.getId()));
    }

    /** Moves trips through UPCOMING/PLANNING -> ONGOING -> COMPLETED based on today's date. */
    @Override
    @Transactional
    public int refreshStatuses() {
        LocalDate today = LocalDate.now();
        int changed = 0;
        for (Trip t : tripRepository.findByStatusIn(EnumSet.of(TripStatus.PLANNING, TripStatus.UPCOMING, TripStatus.ONGOING))) {
            TripStatus next = computeStatus(t.getStatus(), t.getStartDate(), t.getEndDate(), today);
            if (next != t.getStatus()) {
                t.setStatus(next);
                changed++;
            }
        }
        return changed;
    }

    public static TripStatus computeStatus(TripStatus current, LocalDate start, LocalDate end, LocalDate today) {
        if (current == TripStatus.CANCELLED || current == TripStatus.COMPLETED) {
            return current;
        }
        if (end.isBefore(today)) {
            return TripStatus.COMPLETED;
        }
        if (!start.isAfter(today)) {
            return TripStatus.ONGOING;
        }
        return current;
    }

    private void validate(TripRequest req) {
        if (req.endDate().isBefore(req.startDate())) {
            throw new BadRequestException("INVALID_DATES", "End date cannot be before start date");
        }
        long days = ChronoUnit.DAYS.between(req.startDate(), req.endDate()) + 1;
        if (days > MAX_TRIP_DAYS) {
            throw new BadRequestException("TRIP_TOO_LONG", "Trips can be at most " + MAX_TRIP_DAYS + " days long");
        }
        currencyService.validateSupported(req.currency());
        if (req.destinationId() == null && (req.destinationName() == null || req.destinationName().isBlank())) {
            throw new BadRequestException("DESTINATION_REQUIRED", "Choose a destination or enter a destination name");
        }
    }

    private void apply(Trip trip, TripRequest req) {
        trip.setName(req.name().trim());
        if (req.destinationId() != null) {
            Destination d = destinationRepository.findById(req.destinationId())
                    .orElseThrow(() -> NotFoundException.of("Destination", req.destinationId()));
            trip.setDestination(d);
            trip.setDestinationName(req.destinationName() != null && !req.destinationName().isBlank()
                    ? req.destinationName().trim() : d.getName());
        } else {
            trip.setDestination(null);
            trip.setDestinationName(req.destinationName().trim());
        }
        trip.setStartDate(req.startDate());
        trip.setEndDate(req.endDate());
        trip.setTravellerCount(req.travellerCount());
        trip.setTotalBudget(req.totalBudget());
        trip.setCurrency(req.currency());
        trip.setTravelStyle(req.travelStyle());
        trip.setInterests(req.interests() == null ? new ArrayList<>() : new ArrayList<>(req.interests()));
        trip.setNotes(req.notes());
        trip.setVisibility(req.visibility() == null ? TripVisibility.PRIVATE : req.visibility());
        if (req.status() != null) {
            trip.setStatus(req.status());
        }
        trip.setCoverImage(req.coverImage());
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
