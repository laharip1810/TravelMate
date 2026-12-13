package com.travelmate.controller;

import com.travelmate.dto.ItineraryDtos.*;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.ItineraryService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Itinerary")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ItineraryController {
    private final ItineraryService service;

    @GetMapping("/trips/{tripId}/itinerary")
    public ItineraryDto get(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId) {
        return service.get(tripId, user);
    }

    @PostMapping("/trips/{tripId}/itinerary")
    @ResponseStatus(HttpStatus.CREATED)
    public ItineraryMutationResponse add(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId,
                                         @Valid @RequestBody ItineraryItemRequest req) {
        return service.add(tripId, req, user);
    }

    @PutMapping("/trips/{tripId}/itinerary/reorder")
    public ItineraryDto reorder(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId,
                                @Valid @RequestBody ReorderRequest req) {
        return service.reorder(tripId, req, user);
    }

    @PutMapping("/itinerary/{id}")
    public ItineraryMutationResponse update(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                                            @Valid @RequestBody ItineraryItemRequest req) {
        return service.update(id, req, user);
    }

    @PatchMapping("/itinerary/{id}/complete")
    public ItineraryItemDto complete(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                                     @RequestBody CompleteRequest req) {
        return service.setCompleted(id, req.completed(), user);
    }

    @DeleteMapping("/itinerary/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        service.delete(id, user);
        return ResponseEntity.noContent().build();
    }
}
