package com.travelmate.service;

import com.travelmate.dto.ActivityDtos.DestinationRecommendationDto;
import com.travelmate.dto.ActivityDtos.RecommendationDto;
import com.travelmate.dto.BookingDtos.BookingRecordDto;
import com.travelmate.dto.DestinationDtos.DestinationDto;
import com.travelmate.dto.ItineraryDtos.ItineraryItemDto;
import com.travelmate.dto.MiscDtos.*;
import com.travelmate.dto.TripDtos.TripDto;
import com.travelmate.entity.Trip;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.RateSource;
import com.travelmate.entity.enums.TripStatus;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.*;
import com.travelmate.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Aggregates everything the personalised travel journal (home) screen shows. */
@Service
@RequiredArgsConstructor
public class DashboardService {
    private final TripRepository tripRepository;
    private final UserRepository userRepository;
    private final BookingRecordRepository bookingRepository;
    private final ItineraryItemRepository itineraryRepository;
    private final ExpenseRepository expenseRepository;
    private final TripService tripService;
    private final CurrencyService currencyService;
    private final NotificationService notificationService;
    private final RecommendationService recommendationService;
    private final DestinationService destinationService;
    private final FavouriteService favouriteService;
    private final GroupService groupService;

    @Transactional(readOnly = true)
    public DashboardDto dashboard(UserPrincipal principal) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        String reporting = user.getPreference() != null ? user.getPreference().getPreferredCurrency() : "INR";
        List<Trip> trips = tripRepository.findAccessibleByUser(user.getId(), false);
        List<TripDto> dtos = trips.stream().map(t -> tripService.toDto(t, user.getId())).toList();

        List<TripDto> upcoming = dtos.stream().filter(t -> t.status() == TripStatus.UPCOMING)
                .sorted(Comparator.comparing(TripDto::startDate)).toList();
        List<TripDto> planning = dtos.stream().filter(t -> t.status() == TripStatus.PLANNING)
                .sorted(Comparator.comparing(TripDto::startDate)).toList();
        List<TripDto> ongoing = dtos.stream().filter(t -> t.status() == TripStatus.ONGOING).toList();
        long completed = dtos.stream().filter(t -> t.status() == TripStatus.COMPLETED).count();

        // Totals across active trips, converted into the reporting currency (never add raw currencies).
        BigDecimal totalBudget = BigDecimal.ZERO;
        BigDecimal totalSpent = BigDecimal.ZERO;
        RateSource worst = RateSource.IDENTITY;
        List<BudgetSlice> slices = new ArrayList<>();
        for (TripDto t : dtos) {
            if (t.status() == TripStatus.CANCELLED || t.status() == TripStatus.COMPLETED) {
                continue;
            }
            CurrencyService.RateQuote q = currencyService.quote(t.currency(), reporting);
            totalBudget = totalBudget.add(CurrencyService.convert(t.totalBudget(), q));
            totalSpent = totalSpent.add(CurrencyService.convert(t.totalSpent(), q));
            if (CurrencyService.severity(q.source()) > CurrencyService.severity(worst)) {
                worst = q.source();
            }
            slices.add(new BudgetSlice(t.id(), t.name(), t.totalBudget(), t.totalSpent(), t.currency()));
        }
        String rateNote = worst == RateSource.IDENTITY ? null
                : "Totals converted to " + reporting + ". " + CurrencyService.notice(worst, null);

        LocalDateTime now = LocalDateTime.now();
        List<BookingRecordDto> upcomingBookings = bookingRepository.findForUser(user.getId()).stream()
                .filter(b -> b.getStatus() != BookingStatus.CANCELLED && b.getStatus() != BookingStatus.COMPLETED)
                .filter(b -> b.getStartAt() == null || !b.getStartAt().isBefore(now.minusHours(6)))
                .sorted(Comparator.comparing(b -> b.getStartAt() == null ? LocalDateTime.MAX : b.getStartAt()))
                .limit(5).map(b -> DtoMapper.toBookingRecordDto(b, null)).toList();

        Set<Long> tripIds = new HashSet<>();
        trips.forEach(t -> tripIds.add(t.getId()));
        LocalDate today = LocalDate.now();
        List<ItineraryItemDto> nextItems = new ArrayList<>();
        for (int d = 0; d < 14 && nextItems.size() < 6; d++) {
            itineraryRepository.findByDate(today.plusDays(d)).stream()
                    .filter(i -> tripIds.contains(i.getTrip().getId()))
                    .sorted(Comparator.comparing(i -> i.getStartTime() == null ? LocalTime.MAX : i.getStartTime()))
                    .map(i -> DtoMapper.toItineraryItemDto(i, List.of()))
                    .forEach(nextItems::add);
        }

        TripDto focus = !ongoing.isEmpty() ? ongoing.get(0) : !upcoming.isEmpty() ? upcoming.get(0)
                : !planning.isEmpty() ? planning.get(0) : null;
        List<RecommendationDto> suggestions = List.of();
        try {
            suggestions = recommendationService.recommend(new RecommendationService.Params(
                    focus == null ? null : focus.id(), null, null, null, null, null, null, null, null, null, 6), principal);
        } catch (RuntimeException ignored) {
            // recommendations are best-effort on the dashboard
        }

        Set<Long> tripDestinations = new HashSet<>();
        trips.stream().filter(t -> t.getDestination() != null).forEach(t -> tripDestinations.add(t.getDestination().getId()));
        Set<String> interests = user.getPreference() == null ? Set.of() : new HashSet<>(user.getPreference().getInterests());
        List<DestinationDto> recommended = destinationService.recommend(interests,
                        user.getPreference() == null ? null : user.getPreference().getTravelStyle(), null, null,
                        today.getMonthValue(), user.getHomeState(), 12).stream()
                .map(DestinationRecommendationDto::destination)
                .filter(d -> !tripDestinations.contains(d.id())).limit(6).toList();

        List<ActivityFeedItem> feed = new ArrayList<>();
        if (!tripIds.isEmpty()) {
            expenseRepository.findRecentForTrips(tripIds, PageRequest.of(0, 6)).forEach(e -> feed.add(new ActivityFeedItem(
                    "EXPENSE", e.getPaidBy().getFullName() + " added \"" + e.getTitle() + "\"",
                    e.getAmount() + " " + e.getCurrency() + " · " + e.getTrip().getName(),
                    "/app/trips/" + e.getTrip().getId() + "/budget", e.getCreatedAt())));
        }
        bookingRepository.findForUser(user.getId()).stream().limit(6).forEach(b -> feed.add(new ActivityFeedItem(
                "BOOKING", "Booking recorded: " + b.getTitle(), b.getStatus() + (b.getTrip() == null ? "" : " · " + b.getTrip().getName()),
                "/app/bookings", b.getUpdatedAt() == null ? b.getCreatedAt() : b.getUpdatedAt())));
        feed.sort(Comparator.comparing(ActivityFeedItem::at, Comparator.nullsLast(Comparator.reverseOrder())));

        return new DashboardDto(user.getFullName().split(" ")[0],
                user.getPreference() == null ? null : user.getPreference().getHomeCity(),
                upcoming.stream().limit(6).toList(), ongoing, planning.stream().limit(6).toList(),
                upcoming.size(), ongoing.size(), completed, planning.size(), reporting,
                totalBudget, totalSpent, totalBudget.subtract(totalSpent), rateNote, slices, upcomingBookings,
                nextItems.stream().limit(6).toList(), suggestions, recommended,
                favouriteService.list(principal).stream().limit(6).toList(),
                notificationService.latest(user.getId(), 5), notificationService.unreadCount(user.getId()),
                feed.stream().limit(8).toList(), groupService.myInvitations(principal), aiTip(focus, today));
    }

    /** A deterministic prompt idea for TravelMate AI (no AI call on every page load). */
    static String aiTip(TripDto focus, LocalDate today) {
        if (focus == null) {
            return "Not sure where to go next? Ask TravelMate AI: \"Suggest five places to visit in "
                    + (today.getMonthValue() >= 10 || today.getMonthValue() <= 2 ? "Rajasthan this winter" : "the Northeast") + "\".";
        }
        long days = ChronoUnit.DAYS.between(today, focus.startDate());
        if (focus.status() == TripStatus.ONGOING) {
            return "You're in " + focus.destinationName() + " now. Ask TravelMate AI for a relaxed plan for tomorrow.";
        }
        if (days >= 0 && days <= 7) {
            return focus.name() + " starts in " + days + " day" + (days == 1 ? "" : "s")
                    + ". Ask TravelMate AI for a packing list for " + focus.destinationName() + ".";
        }
        return "Ask TravelMate AI to draft a day-wise plan for " + focus.destinationName() + " within your budget.";
    }
}
