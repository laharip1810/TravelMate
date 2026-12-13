package com.travelmate.controller;

import com.travelmate.dto.ActivityDtos.DestinationRecommendationDto;
import com.travelmate.dto.CommonDtos.PageResponse;
import com.travelmate.dto.DestinationDtos.*;
import com.travelmate.dto.HotelDtos.HotelDto;
import com.travelmate.entity.enums.RegionType;
import com.travelmate.entity.enums.TravelStyle;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.DestinationService;
import com.travelmate.service.HotelService;
import com.travelmate.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Tag(name = "Destinations, states & union territories")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class DestinationController {
    private final DestinationService destinationService;
    private final HotelService hotelService;
    private final UserService userService;

    @GetMapping("/states")
    public List<StateDto> states(@RequestParam(required = false) RegionType type) {
        return destinationService.states(type);
    }

    @GetMapping("/states/{idOrSlug}")
    public StateDetailDto state(@PathVariable String idOrSlug) {
        return destinationService.state(idOrSlug);
    }

    @GetMapping("/states/{idOrSlug}/districts")
    public List<DistrictDto> districts(@PathVariable String idOrSlug) {
        return destinationService.districts(idOrSlug);
    }

    @GetMapping("/destinations")
    public PageResponse<DestinationDto> search(@RequestParam(required = false) String q,
                                               @RequestParam(required = false) String state,
                                               @RequestParam(required = false) Long districtId,
                                               @RequestParam(required = false) String category,
                                               @RequestParam(required = false) BigDecimal minBudget,
                                               @RequestParam(required = false) BigDecimal maxBudget,
                                               @RequestParam(required = false) Integer month,
                                               @RequestParam(required = false) Integer maxDays,
                                               @RequestParam(required = false) TravelStyle travelStyle,
                                               @RequestParam(defaultValue = "popularity") String sort,
                                               @RequestParam(required = false) String direction,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "12") int size) {
        return destinationService.search(new DestinationService.SearchParams(q, state, districtId, category, minBudget,
                maxBudget, month, maxDays, travelStyle, sort, direction, page, size));
    }

    @GetMapping("/destinations/featured")
    public List<DestinationDto> featured() {
        return destinationService.featured();
    }

    @GetMapping("/destinations/collections")
    public List<CollectionDto> collections() {
        return destinationService.collections();
    }

    @GetMapping("/destinations/categories")
    public List<String> categories() {
        return destinationService.categories();
    }

    /**
     * Destination recommendations. Anonymous callers get results from the given parameters only;
     * signed-in users also get their saved interests, travel style and home state applied.
     */
    @GetMapping("/destinations/recommendations")
    public List<DestinationRecommendationDto> recommend(@AuthenticationPrincipal UserPrincipal user,
                                                        @RequestParam(required = false) List<String> interests,
                                                        @RequestParam(required = false) TravelStyle travelStyle,
                                                        @RequestParam(required = false) BigDecimal dailyBudget,
                                                        @RequestParam(required = false) Integer days,
                                                        @RequestParam(required = false) Integer month,
                                                        @RequestParam(defaultValue = "8") int limit) {
        Set<String> wanted = new HashSet<>(interests == null ? List.of() : interests);
        TravelStyle style = travelStyle;
        String homeState = null;
        if (user != null) {
            var me = userService.me(user.getId());
            if (wanted.isEmpty() && me.preferences() != null && me.preferences().interests() != null) {
                wanted.addAll(me.preferences().interests());
            }
            if (style == null && me.preferences() != null) {
                style = me.preferences().travelStyle();
            }
            homeState = me.homeState();
        }
        return destinationService.recommend(wanted, style, dailyBudget, days, month, homeState, limit);
    }

    @GetMapping("/destinations/{idOrSlug}")
    public DestinationDetailDto get(@PathVariable String idOrSlug) {
        return destinationService.detail(idOrSlug);
    }

    @GetMapping("/destinations/{id}/attractions")
    public List<AttractionDto> attractions(@PathVariable Long id) {
        return destinationService.attractions(id);
    }

    @GetMapping("/destinations/{id}/nearby")
    public List<NearbyDto> nearby(@PathVariable Long id, @RequestParam(defaultValue = "150") double radiusKm,
                                  @RequestParam(defaultValue = "8") int limit) {
        return destinationService.nearby(id, radiusKm, limit);
    }

    @GetMapping("/destinations/{id}/hotels")
    public List<HotelDto> hotels(@PathVariable Long id) {
        return hotelService.forDestination(id);
    }
}
