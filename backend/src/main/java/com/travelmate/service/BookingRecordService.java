package com.travelmate.service;

import com.travelmate.dto.BookingDtos.*;
import com.travelmate.dto.ItineraryDtos.ItineraryItemRequest;
import com.travelmate.dto.ItineraryDtos.ItineraryMutationResponse;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.BookingType;
import com.travelmate.entity.enums.MemberRole;
import com.travelmate.entity.enums.NotificationType;
import com.travelmate.exception.BadRequestException;
import com.travelmate.exception.ForbiddenException;
import com.travelmate.exception.NotFoundException;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.*;
import com.travelmate.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

/**
 * Manual booking records. A traveller books a hotel, train, flight or bus on the provider's own
 * site and records the details here. TravelMate never reserves, charges, refunds or confirms anything.
 */
@Service
@RequiredArgsConstructor
public class BookingRecordService {
    private final BookingRecordRepository repository;
    private final UserRepository userRepository;
    private final HotelRepository hotelRepository;
    private final ExpenseRepository expenseRepository;
    private final TripMemberRepository memberRepository;
    private final TripAccessService access;
    private final ItineraryService itineraryService;
    private final ItineraryItemRepository itineraryItemRepository;
    private final ExpenseService expenseService;
    private final CurrencyService currencyService;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public List<BookingRecordDto> mine(UserPrincipal user, BookingStatus status) {
        return repository.findForUser(user.getId()).stream()
                .filter(b -> status == null || b.getStatus() == status)
                .map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<BookingRecordDto> forTrip(Long tripId, UserPrincipal user) {
        access.requireView(tripId, user);
        return repository.findForTrip(tripId).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public BookingRecordDto get(Long id, UserPrincipal user) {
        return toDto(requireView(id, user));
    }

    @Transactional
    public BookingRecordDto create(BookingRecordRequest req, UserPrincipal principal) {
        BookingRecord b = new BookingRecord();
        b.setUser(userRepository.findById(principal.getId()).orElseThrow(() -> NotFoundException.of("User", principal.getId())));
        apply(b, req, principal);
        b.setStatus(req.status() == null ? BookingStatus.PLANNED : req.status());
        BookingRecord saved = repository.save(b);
        if (saved.getTrip() != null) {
            notifyMembers(saved, "Booking added: " + saved.getTitle(),
                    principal.getFullName() + " recorded a " + pretty(saved.getBookingType()) + " booking ("
                            + pretty(saved.getStatus()) + ") for " + saved.getTrip().getName() + ".");
        }
        return toDto(saved);
    }

    @Transactional
    public BookingRecordDto update(Long id, BookingRecordRequest req, UserPrincipal principal) {
        BookingRecord b = requireEdit(id, principal);
        BookingStatus before = b.getStatus();
        apply(b, req, principal);
        if (req.status() != null && req.status() != before) {
            b.setStatus(req.status());
            statusChanged(b, before, principal);
        }
        return toDto(b);
    }

    @Transactional
    public BookingRecordDto updateStatus(Long id, BookingStatus status, UserPrincipal principal) {
        BookingRecord b = requireEdit(id, principal);
        BookingStatus before = b.getStatus();
        if (before != status) {
            b.setStatus(status);
            statusChanged(b, before, principal);
        }
        return toDto(b);
    }

    @Transactional
    public void delete(Long id, UserPrincipal principal) {
        BookingRecord b = requireEdit(id, principal);
        expenseRepository.findFirstByBookingRecordId(b.getId()).ifPresent(e -> e.setBookingRecord(null));
        repository.delete(b);
    }

    /** Adds the booking to the trip itinerary on the day it starts (or day 1 when undated). */
    @Transactional
    public BookingRecordDto addToItinerary(Long id, UserPrincipal principal) {
        BookingRecord b = requireEdit(id, principal);
        if (b.getTrip() == null) {
            throw new BadRequestException("NO_TRIP", "Link this booking to a trip first");
        }
        if (b.getItineraryItem() != null) {
            return toDto(b);
        }
        Trip trip = access.requireEdit(b.getTrip().getId(), principal);
        int day = 1;
        if (b.getStartAt() != null) {
            LocalDate date = b.getStartAt().toLocalDate();
            if (date.isBefore(trip.getStartDate()) || date.isAfter(trip.getEndDate())) {
                throw new BadRequestException("OUTSIDE_TRIP", "The booking date is outside the trip dates");
            }
            day = (int) ChronoUnit.DAYS.between(trip.getStartDate(), date) + 1;
        }
        String location = b.getBookingType() == BookingType.HOTEL
                ? (b.getHotel() != null ? b.getHotel().getName() : b.getTitle())
                : b.getFromLocation();
        boolean sameDay = b.getStartAt() != null && b.getEndAt() != null
                && b.getStartAt().toLocalDate().equals(b.getEndAt().toLocalDate());
        String desc = "From your booking record" + (b.getReferenceNumber() == null ? "" : " - ref " + b.getReferenceNumber())
                + (b.getToLocation() == null ? "" : ". To: " + b.getToLocation());
        ItineraryItemRequest req = new ItineraryItemRequest(day, b.getTitle(), desc, null, location, null, null,
                b.getStartAt() == null ? null : b.getStartAt().toLocalTime(),
                sameDay ? b.getEndAt().toLocalTime() : null, b.getAmount(),
                b.getAmount() == null ? null : b.getCurrency(), b.getNotes());
        ItineraryMutationResponse res = itineraryService.add(trip.getId(), req, principal);
        b.setItineraryItem(itineraryItemRepository.findById(res.item().id()).orElse(null));
        return toDto(b);
    }

    @Transactional
    public BookingRecordDto recordExpense(Long id, RecordExpenseRequest req, UserPrincipal principal) {
        BookingRecord b = requireEdit(id, principal);
        if (b.getTrip() != null) {
            access.requireEdit(b.getTrip().getId(), principal);
        }
        User payer = null;
        if (req != null && req.paidByUserId() != null) {
            if (b.getTrip() == null || !access.isMember(b.getTrip().getId(), req.paidByUserId())) {
                throw new BadRequestException("NOT_MEMBER", "The payer must be a member of the trip");
            }
            payer = userRepository.findById(req.paidByUserId()).orElse(null);
        }
        expenseService.recordBookingExpense(b, req == null ? null : req.category(), payer);
        return toDto(b);
    }

    // ------------------------------------------------------------------ helpers

    private void apply(BookingRecord b, BookingRecordRequest r, UserPrincipal principal) {
        if (r.startAt() != null && r.endAt() != null && r.endAt().isBefore(r.startAt())) {
            throw new BadRequestException("INVALID_DATES", "End must be after start");
        }
        Trip trip = null;
        if (r.tripId() != null) {
            trip = access.requireEdit(r.tripId(), principal);
        }
        b.setTrip(trip);
        Hotel hotel = r.hotelId() == null ? null
                : hotelRepository.findById(r.hotelId()).orElseThrow(() -> NotFoundException.of("Hotel", r.hotelId()));
        b.setHotel(hotel);
        b.setBookingType(r.bookingType());
        b.setTitle(r.title().trim());
        b.setProviderName(DestinationService.blankToNull(r.providerName()));
        b.setProviderUrl(DestinationService.blankToNull(r.providerUrl()));
        b.setReferenceNumber(DestinationService.blankToNull(r.referenceNumber()));
        b.setFromLocation(DestinationService.blankToNull(r.fromLocation()));
        b.setToLocation(DestinationService.blankToNull(r.toLocation()));
        b.setStartAt(r.startAt());
        b.setEndAt(r.endAt());
        b.setTravellerCount(r.travellerCount() == null ? 1 : r.travellerCount());
        String currency = r.currency() == null ? (trip != null ? trip.getCurrency() : "INR") : r.currency();
        currencyService.validateSupported(currency);
        b.setCurrency(currency);
        b.setAmount(r.amount());
        b.setNotes(r.notes());
    }

    private void statusChanged(BookingRecord b, BookingStatus before, UserPrincipal principal) {
        String msg = "\"" + b.getTitle() + "\" changed from " + pretty(before) + " to " + pretty(b.getStatus())
                + ". (Status recorded in TravelMate; check with the provider for their records.)";
        notificationService.notifyUserId(b.getUser().getId(), NotificationType.BOOKING_STATUS,
                "Booking " + pretty(b.getStatus()).toLowerCase(Locale.ROOT), msg, "/app/bookings", "BOOKING", b.getId());
        if (b.getTrip() != null) {
            notifyMembers(b, "Booking " + pretty(b.getStatus()).toLowerCase(Locale.ROOT) + ": " + b.getTitle(),
                    principal.getFullName() + " marked \"" + b.getTitle() + "\" as " + pretty(b.getStatus()) + ".");
        }
    }

    private void notifyMembers(BookingRecord b, String title, String message) {
        Long actor = b.getUser().getId();
        memberRepository.findByTripIdWithUser(b.getTrip().getId()).stream()
                .filter(m -> !m.getUser().getId().equals(actor))
                .forEach(m -> notificationService.notify(m.getUser(), NotificationType.BOOKING_STATUS, title, message,
                        "/app/trips/" + b.getTrip().getId() + "/bookings", "BOOKING", b.getId()));
    }

    private BookingRecord find(Long id) {
        return repository.findById(id).orElseThrow(() -> NotFoundException.of("Booking record", id));
    }

    /** Owner of the record, or any member of its trip, can view it. Others get 404. */
    private BookingRecord requireView(Long id, UserPrincipal user) {
        BookingRecord b = find(id);
        if (b.getUser().getId().equals(user.getId())) {
            return b;
        }
        if (b.getTrip() != null && access.isMember(b.getTrip().getId(), user.getId())) {
            return b;
        }
        throw NotFoundException.of("Booking record", id);
    }

    /** The person who recorded it, or the trip owner, can change it. Viewers and other members cannot. */
    private BookingRecord requireEdit(Long id, UserPrincipal user) {
        BookingRecord b = requireView(id, user);
        if (b.getUser().getId().equals(user.getId())) {
            return b;
        }
        boolean owner = b.getTrip() != null && access.roleOf(b.getTrip().getId(), user.getId())
                .map(r -> r == MemberRole.OWNER).orElse(false);
        if (!owner) {
            throw new ForbiddenException("Only the person who recorded this booking or the trip owner can change it");
        }
        return b;
    }

    private BookingRecordDto toDto(BookingRecord b) {
        Long expenseId = b.getId() == null ? null
                : expenseRepository.findFirstByBookingRecordId(b.getId()).map(Expense::getId).orElse(null);
        return DtoMapper.toBookingRecordDto(b, expenseId);
    }

    static String pretty(Enum<?> e) {
        String s = e.name().replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
