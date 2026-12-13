package com.travelmate.controller;

import com.travelmate.dto.CommonDtos.PageResponse;
import com.travelmate.dto.HotelDtos.HotelDto;
import com.travelmate.dto.HotelDtos.HotelRequest;
import com.travelmate.entity.enums.PriceTier;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.HotelService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Stays (hotels, resorts, hostels, homestays)")
@RestController
@RequestMapping("/api/hotels")
@RequiredArgsConstructor
public class HotelController {
    private final HotelService hotelService;

    @GetMapping
    public PageResponse<HotelDto> search(@RequestParam(required = false) String q,
                                         @RequestParam(required = false) Long destinationId,
                                         @RequestParam(required = false) String state,
                                         @RequestParam(required = false) PropertyType type,
                                         @RequestParam(required = false) PriceTier tier,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "24") int size) {
        return hotelService.search(q, destinationId, state, type, tier, page, size);
    }

    @GetMapping("/{id}")
    public HotelDto get(@PathVariable Long id) {
        return hotelService.get(id);
    }

    /** Travellers can add a stay they found elsewhere so it can be saved to a trip. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public HotelDto create(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody HotelRequest req) {
        return hotelService.create(req, user, false);
    }

    @PutMapping("/{id}")
    public HotelDto update(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                           @Valid @RequestBody HotelRequest req) {
        return hotelService.update(id, req, user, false);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        hotelService.delete(id, user, false);
    }
}
