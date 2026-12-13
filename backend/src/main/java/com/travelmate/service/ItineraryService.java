package com.travelmate.service;

import com.travelmate.dto.ItineraryDtos.*;
import com.travelmate.entity.Activity;
import com.travelmate.entity.ItineraryItem;
import com.travelmate.entity.Trip;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.NotificationType;
import com.travelmate.exception.BadRequestException;
import com.travelmate.exception.NotFoundException;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.ActivityRepository;
import com.travelmate.repository.ItineraryItemRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.UserPrincipal;
import com.travelmate.util.MoneyUtils;
import com.travelmate.util.TimeUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ItineraryService {
    private final ItineraryItemRepository itemRepository;
    private final ActivityRepository activityRepository;
    private final UserRepository userRepository;
    private final TripAccessService access;
    private final NotificationService notificationService;
    private final CurrencyService currencyService;

    /** Returns, for every item id, the ids of items on the same day whose time ranges overlap it. */
    public static Map<Long, List<Long>> detectConflicts(Collection<ItineraryItem> items) {
        Map<Long, List<Long>> result = new HashMap<>();
        Map<Integer, List<ItineraryItem>> byDay = items.stream().collect(Collectors.groupingBy(ItineraryItem::getDayNumber));
        for (List<ItineraryItem> day : byDay.values()) {
            for (int i = 0; i < day.size(); i++) {
                for (int j = i + 1; j < day.size(); j++) {
                    ItineraryItem a = day.get(i);
                    ItineraryItem b = day.get(j);
                    if (TimeUtils.overlaps(a.getStartTime(), a.getEndTime(), b.getStartTime(), b.getEndTime())) {
                        result.computeIfAbsent(a.getId(), k -> new ArrayList<>()).add(b.getId());
                        result.computeIfAbsent(b.getId(), k -> new ArrayList<>()).add(a.getId());
                    }
                }
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public ItineraryDto get(Long tripId, UserPrincipal user) {
        Trip trip = access.requireView(tripId, user);
        return build(trip);
    }

    private ItineraryDto build(Trip trip) {
        List<ItineraryItem> items = itemRepository.findByTripIdOrdered(trip.getId());
        Map<Long, List<Long>> conflicts = detectConflicts(items);
        Map<Integer, List<ItineraryItem>> byDay = items.stream()
                .collect(Collectors.groupingBy(ItineraryItem::getDayNumber, TreeMap::new, Collectors.toList()));
        List<ItineraryDayDto> days = new ArrayList<>();
        for (int d = 1; d <= trip.getDurationDays(); d++) {
            List<ItineraryItem> dayItems = new ArrayList<>(byDay.getOrDefault(d, List.of()));
            dayItems.sort(Comparator.comparingInt(ItineraryItem::getSortOrder)
                    .thenComparing(i -> i.getStartTime() == null ? LocalTime.MAX : i.getStartTime()));
            BigDecimal total = BigDecimal.ZERO;
            for (ItineraryItem i : dayItems) {
                if (i.getEstimatedCost() != null) {
                    String cur = i.getCurrency() == null ? trip.getCurrency() : i.getCurrency();
                    total = total.add(currencyService.convert(i.getEstimatedCost(), cur, trip.getCurrency()));
                }
            }
            List<ItineraryItemDto> dtos = dayItems.stream()
                    .map(i -> DtoMapper.toItineraryItemDto(i, conflicts.get(i.getId()))).toList();
            boolean has = dtos.stream().anyMatch(x -> !x.conflictsWith().isEmpty());
            days.add(new ItineraryDayDto(d, trip.getStartDate().plusDays(d - 1L), dtos, MoneyUtils.scale(total), has));
        }
        int conflictPairs = conflicts.values().stream().mapToInt(List::size).sum() / 2;
        return new ItineraryDto(trip.getId(), trip.getName(), trip.getStartDate(), trip.getEndDate(),
                trip.getCurrency(), days, conflictPairs);
    }

    @Transactional
    public ItineraryMutationResponse add(Long tripId, ItineraryItemRequest req, UserPrincipal user) {
        Trip trip = access.requireEdit(tripId, user);
        ItineraryItem item = new ItineraryItem();
        item.setTrip(trip);
        item.setCreatedBy(userRepository.getReferenceById(user.getId()));
        apply(trip, item, req);
        item.setSortOrder(nextSortOrder(tripId, item.getDayNumber()));
        itemRepository.save(item);
        return afterMutation(trip, item, user);
    }

    @Transactional
    public ItineraryMutationResponse update(Long itemId, ItineraryItemRequest req, UserPrincipal user) {
        ItineraryItem item = findItem(itemId);
        Trip trip = access.requireEdit(item.getTrip().getId(), user);
        int oldDay = item.getDayNumber();
        apply(trip, item, req);
        if (oldDay != item.getDayNumber()) {
            item.setSortOrder(nextSortOrder(trip.getId(), item.getDayNumber()));
        }
        return afterMutation(trip, item, user);
    }

    @Transactional
    public void delete(Long itemId, UserPrincipal user) {
        ItineraryItem item = findItem(itemId);
        access.requireEdit(item.getTrip().getId(), user);
        itemRepository.delete(item);
    }

    @Transactional
    public ItineraryItemDto setCompleted(Long itemId, boolean completed, UserPrincipal user) {
        ItineraryItem item = findItem(itemId);
        access.requireEdit(item.getTrip().getId(), user);
        item.setCompleted(completed);
        return DtoMapper.toItineraryItemDto(item, List.of());
    }

    /** Reorders items and/or moves them between days in one transaction. */
    @Transactional
    public ItineraryDto reorder(Long tripId, ReorderRequest req, UserPrincipal user) {
        Trip trip = access.requireEdit(tripId, user);
        Map<Long, ItineraryItem> items = itemRepository.findByTripIdOrdered(tripId).stream()
                .collect(Collectors.toMap(ItineraryItem::getId, i -> i));
        for (ReorderEntry e : req.items()) {
            ItineraryItem item = items.get(e.itemId());
            if (item == null) {
                throw new BadRequestException("Item " + e.itemId() + " does not belong to this trip");
            }
            validateDay(trip, e.dayNumber());
            item.setDayNumber(e.dayNumber());
            item.setItemDate(trip.getStartDate().plusDays(e.dayNumber() - 1L));
            item.setSortOrder(e.sortOrder());
        }
        itemRepository.flush();
        return build(trip);
    }

    private ItineraryMutationResponse afterMutation(Trip trip, ItineraryItem item, UserPrincipal user) {
        itemRepository.flush();
        List<ItineraryItem> sameDay = itemRepository.findByTripIdAndDayNumberOrderBySortOrderAsc(trip.getId(), item.getDayNumber());
        List<ConflictDto> conflicts = sameDay.stream()
                .filter(o -> !o.getId().equals(item.getId()))
                .filter(o -> TimeUtils.overlaps(item.getStartTime(), item.getEndTime(), o.getStartTime(), o.getEndTime()))
                .map(o -> new ConflictDto(o.getId(), o.getTitle(), o.getStartTime(), o.getEndTime()))
                .toList();
        String warning = null;
        if (!conflicts.isEmpty()) {
            warning = "\"" + item.getTitle() + "\" overlaps with " + conflicts.stream().map(ConflictDto::title)
                    .collect(Collectors.joining(", ")) + " on day " + item.getDayNumber() + ".";
            User u = userRepository.getReferenceById(user.getId());
            notificationService.notify(u, NotificationType.ITINERARY_CONFLICT, "Itinerary conflict", warning,
                    "/app/trips/" + trip.getId() + "/itinerary", "ITINERARY_ITEM", item.getId());
        }
        List<Long> ids = conflicts.stream().map(ConflictDto::itemId).toList();
        return new ItineraryMutationResponse(DtoMapper.toItineraryItemDto(item, ids), conflicts, warning);
    }

    private void apply(Trip trip, ItineraryItem item, ItineraryItemRequest req) {
        validateDay(trip, req.dayNumber());
        Activity activity = null;
        if (req.activityId() != null) {
            activity = activityRepository.findById(req.activityId())
                    .orElseThrow(() -> NotFoundException.of("Activity", req.activityId()));
        }
        String title = req.title() != null && !req.title().isBlank() ? req.title().trim()
                : activity != null ? activity.getName() : null;
        if (title == null) {
            throw new BadRequestException("TITLE_REQUIRED", "Title is required");
        }
        LocalTime start = req.startTime();
        LocalTime end = req.endTime();
        if (activity != null && start != null && end == null) {
            long minutes = Math.round(activity.getDurationHours().doubleValue() * 60);
            LocalTime computed = start.plusMinutes(minutes);
            end = computed.isBefore(start) ? LocalTime.of(23, 59) : computed;
        }
        if ((start == null) != (end == null)) {
            throw new BadRequestException("INVALID_TIME", "Provide both start and end time, or neither");
        }
        if (start != null && !end.isAfter(start)) {
            throw new BadRequestException("INVALID_TIME", "End time must be after start time");
        }
        if (req.currency() != null) {
            currencyService.validateSupported(req.currency());
        }
        item.setDayNumber(req.dayNumber());
        item.setItemDate(trip.getStartDate().plusDays(req.dayNumber() - 1L));
        item.setTitle(title);
        item.setDescription(req.description() != null ? req.description() : activity != null && item.getId() == null ? activity.getDescription() : item.getDescription());
        item.setActivity(activity);
        item.setLocationName(req.locationName() != null ? req.locationName() : activity != null ? (activity.getAttraction() != null ? activity.getAttraction().getName() : activity.getDestination().getName()) : null);
        item.setLatitude(req.latitude() != null ? req.latitude() : activity != null ? activity.resolvedLatitude() : null);
        item.setLongitude(req.longitude() != null ? req.longitude() : activity != null ? activity.resolvedLongitude() : null);
        item.setStartTime(start);
        item.setEndTime(end);
        item.setEstimatedCost(req.estimatedCost() != null ? req.estimatedCost() : activity != null ? activity.getEstimatedCost() : null);
        item.setCurrency(req.currency() != null ? req.currency() : activity != null ? activity.getCurrency() : trip.getCurrency());
        item.setNotes(req.notes());
    }

    private void validateDay(Trip trip, int day) {
        if (day < 1 || day > trip.getDurationDays()) {
            LocalDate last = trip.getEndDate();
            throw new BadRequestException("DATE_OUT_OF_RANGE", "Day " + day + " is outside the trip dates ("
                    + trip.getStartDate() + " to " + last + ", " + trip.getDurationDays() + " days)");
        }
    }

    private int nextSortOrder(Long tripId, int day) {
        return itemRepository.findByTripIdAndDayNumberOrderBySortOrderAsc(tripId, day).stream()
                .mapToInt(ItineraryItem::getSortOrder).max().orElse(-1) + 1;
    }

    private ItineraryItem findItem(Long id) {
        return itemRepository.findById(id).orElseThrow(() -> NotFoundException.of("Itinerary item", id));
    }
}
