package com.travelmate.scheduler;

import com.travelmate.repository.BookingRecordRepository;

import com.travelmate.entity.BookingRecord;
import com.travelmate.entity.enums.BookingStatus;

import com.travelmate.entity.ItineraryItem;
import com.travelmate.entity.Trip;
import com.travelmate.entity.TripMember;
import com.travelmate.entity.enums.NotificationType;
import com.travelmate.entity.enums.TripStatus;
import com.travelmate.repository.ItineraryItemRepository;
import com.travelmate.repository.RevokedTokenRepository;
import com.travelmate.repository.TripMemberRepository;
import com.travelmate.repository.TripRepository;
import com.travelmate.service.NotificationService;
import com.travelmate.service.TripService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class MaintenanceScheduler {
    private final BookingRecordRepository bookingRepository;
    private final TripService tripService;
    private final TripRepository tripRepository;
    private final TripMemberRepository memberRepository;
    private final ItineraryItemRepository itineraryRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final NotificationService notificationService;

    /** Hourly: trip status transitions, reminders and token cleanup. */
    @Scheduled(fixedDelay = 3_600_000, initialDelay = 20_000)
    @Transactional
    public void hourly() {
        int changed = tripService.refreshStatuses();
        if (changed > 0) {
            log.info("Updated status of {} trips", changed);
        }
        LocalDate in3Days = LocalDate.now().plusDays(3);
        for (Trip t : tripRepository.findStartingOn(in3Days, EnumSet.of(TripStatus.PLANNING, TripStatus.UPCOMING))) {
            for (TripMember m : memberRepository.findByTripIdWithUser(t.getId())) {
                notificationService.notifyOnce(m.getUser(), NotificationType.TRIP_REMINDER, "Trip in 3 days",
                        "\"" + t.getName() + "\" to " + t.getDestinationName() + " starts on " + t.getStartDate() + ".",
                        "/app/trips/" + t.getId(), "TRIP", t.getId());
            }
        }
        for (ItineraryItem i : itineraryRepository.findByDate(LocalDate.now().plusDays(1))) {
            for (TripMember m : memberRepository.findByTripIdWithUser(i.getTrip().getId())) {
                notificationService.notifyOnce(m.getUser(), NotificationType.UPCOMING_ACTIVITY, "Tomorrow: " + i.getTitle(),
                        "Scheduled " + (i.getStartTime() != null ? "at " + i.getStartTime() + " " : "") + "on day "
                                + i.getDayNumber() + " of \"" + i.getTrip().getName() + "\".",
                        "/app/trips/" + i.getTrip().getId() + "/itinerary", "ITINERARY_ITEM", i.getId());
            }
        }
        LocalDateTime now = LocalDateTime.now();
        for (BookingRecord b : bookingRepository.findStartingBetween(BookingStatus.CONFIRMED, now, now.plusHours(24))) {
            notificationService.notifyOnce(b.getUser(), NotificationType.TRIP_REMINDER, "Coming up: " + b.getTitle(),
                    "Your recorded booking starts at " + b.getStartAt().toLocalTime() + " on " + b.getStartAt().toLocalDate()
                            + (b.getReferenceNumber() == null ? "." : " (ref " + b.getReferenceNumber() + ")."),
                    "/app/bookings", "BOOKING", b.getId());
        }
        revokedTokenRepository.deleteExpired(now);
    }
}
