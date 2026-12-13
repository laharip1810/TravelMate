package com.travelmate.controller;

import com.travelmate.dto.BookingDtos.*;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.BookingRecordService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Booking records: details of bookings made outside TravelMate. No reservations or payments here. */
@Tag(name = "Booking records")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class BookingController {
    private final BookingRecordService service;

    @GetMapping("/bookings")
    public List<BookingRecordDto> mine(@AuthenticationPrincipal UserPrincipal user,
                                       @RequestParam(required = false) BookingStatus status) {
        return service.mine(user, status);
    }

    @GetMapping("/trips/{tripId}/bookings")
    public List<BookingRecordDto> forTrip(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId) {
        return service.forTrip(tripId, user);
    }

    @GetMapping("/bookings/{id}")
    public BookingRecordDto get(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return service.get(id, user);
    }

    @PostMapping("/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    public BookingRecordDto create(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody BookingRecordRequest req) {
        return service.create(req, user);
    }

    @PutMapping("/bookings/{id}")
    public BookingRecordDto update(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                                   @Valid @RequestBody BookingRecordRequest req) {
        return service.update(id, req, user);
    }

    @PatchMapping("/bookings/{id}/status")
    public BookingRecordDto status(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                                   @Valid @RequestBody StatusRequest req) {
        return service.updateStatus(id, req.status(), user);
    }

    @PostMapping("/bookings/{id}/itinerary")
    public BookingRecordDto addToItinerary(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return service.addToItinerary(id, user);
    }

    @PostMapping("/bookings/{id}/expense")
    public BookingRecordDto recordExpense(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                                          @RequestBody(required = false) RecordExpenseRequest req) {
        return service.recordExpense(id, req, user);
    }

    @DeleteMapping("/bookings/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        service.delete(id, user);
    }
}
