package com.travelmate.controller;

import com.travelmate.dto.ActivityDtos.ActivityDto;
import com.travelmate.dto.ActivityDtos.RecommendationDto;
import com.travelmate.dto.CommonDtos.PageResponse;
import com.travelmate.entity.enums.ActivityCategory;
import com.travelmate.entity.enums.TravelStyle;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.ActivityService;
import com.travelmate.service.RecommendationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@Tag(name = "Activities & recommendations")
@RestController
@RequestMapping("/api/activities")
@RequiredArgsConstructor
public class ActivityController {
    private final ActivityService activityService;
    private final RecommendationService recommendationService;

    @GetMapping
    public PageResponse<ActivityDto> search(@RequestParam(required = false) String q,
                                            @RequestParam(required = false) Long destinationId,
                                            @RequestParam(required = false) String state,
                                            @RequestParam(required = false) ActivityCategory category,
                                            @RequestParam(required = false) BigDecimal maxCost,
                                            @RequestParam(defaultValue = "name") String sort,
                                            @RequestParam(required = false) String direction,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "24") int size) {
        return activityService.search(q, destinationId, state, category, maxCost, sort, direction, page, size);
    }

    @GetMapping("/recommendations")
    public List<RecommendationDto> recommendations(@AuthenticationPrincipal UserPrincipal user,
                                                   @RequestParam(required = false) Long tripId,
                                                   @RequestParam(required = false) Long destinationId,
                                                   @RequestParam(required = false) Double lat,
                                                   @RequestParam(required = false) Double lng,
                                                   @RequestParam(required = false) List<String> interests,
                                                   @RequestParam(required = false) TravelStyle travelStyle,
                                                   @RequestParam(required = false) BigDecimal maxBudget,
                                                   @RequestParam(required = false) String currency,
                                                   @RequestParam(required = false) Double availableHours,
                                                   @RequestParam(required = false) Double maxDistanceKm,
                                                   @RequestParam(required = false) Integer limit) {
        return recommendationService.recommend(new RecommendationService.Params(tripId, destinationId, lat, lng,
                interests, travelStyle, maxBudget, currency, availableHours, maxDistanceKm, limit), user);
    }

    @GetMapping("/{id}")
    public ActivityDto get(@PathVariable Long id) {
        return activityService.get(id);
    }
}
