package com.travelmate.controller;

import com.travelmate.dto.MiscDtos.MapPointDto;
import com.travelmate.dto.TripDtos.TripDto;
import com.travelmate.dto.TripDtos.TripRequest;
import com.travelmate.dto.TripDtos.TripStatusRequest;
import com.travelmate.entity.enums.TripStatus;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.MapService;
import com.travelmate.service.TripService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Trips")
@RestController
@RequestMapping("/api/trips")
@RequiredArgsConstructor
public class TripController {
    private final TripService tripService;
    private final MapService mapService;

    @GetMapping
    public List<TripDto> list(@AuthenticationPrincipal UserPrincipal user,
                              @RequestParam(required = false) TripStatus status,
                              @RequestParam(defaultValue = "false") boolean includeArchived) {
        return tripService.list(user, status, includeArchived);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TripDto create(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody TripRequest req) {
        return tripService.create(req, user);
    }

    @GetMapping("/{id}")
    public TripDto get(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return tripService.get(id, user);
    }

    @PutMapping("/{id}")
    public TripDto update(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                          @Valid @RequestBody TripRequest req) {
        return tripService.update(id, req, user);
    }

    @PatchMapping("/{id}/status")
    public TripDto status(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                          @Valid @RequestBody TripStatusRequest req) {
        return tripService.updateStatus(id, req.status(), user);
    }

    @PatchMapping("/{id}/archive")
    public TripDto archive(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                           @RequestParam(defaultValue = "true") boolean archived) {
        return tripService.setArchived(id, archived, user);
    }

    @PostMapping("/{id}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    public TripDto duplicate(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return tripService.duplicate(id, user);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        tripService.delete(id, user);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/map")
    public List<MapPointDto> map(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return mapService.tripPoints(id, user);
    }
}
