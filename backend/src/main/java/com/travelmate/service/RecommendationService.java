package com.travelmate.service;

import com.travelmate.dto.ActivityDtos.RecommendationDto;
import com.travelmate.entity.Activity;
import com.travelmate.entity.Destination;
import com.travelmate.entity.Trip;
import com.travelmate.entity.User;
import com.travelmate.entity.UserPreference;
import com.travelmate.entity.enums.TravelStyle;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.ActivityRepository;
import com.travelmate.repository.ExpenseRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
@RequiredArgsConstructor
public class RecommendationService {
    private final ActivityRepository activityRepository;
    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;
    private final DestinationService destinationService;
    private final TripAccessService access;
    private final CurrencyService currencyService;

    public record Params(Long tripId, Long destinationId, Double lat, Double lng, List<String> interests,
                         TravelStyle travelStyle, BigDecimal maxBudget, String currency, Double availableHours,
                         Double maxDistanceKm, Integer limit) {
    }

    @Transactional(readOnly = true)
    public List<RecommendationDto> recommend(Params p, UserPrincipal principal) {
        Set<String> interests = new HashSet<>(p.interests() == null ? List.of() : p.interests());
        TravelStyle style = p.travelStyle();
        BigDecimal maxBudget = p.maxBudget();
        String budgetCurrency = p.currency();
        Double lat = p.lat();
        Double lng = p.lng();
        Long destinationId = p.destinationId();

        if (principal != null) {
            User user = userRepository.findById(principal.getId()).orElse(null);
            UserPreference pref = user == null ? null : user.getPreference();
            if (pref != null) {
                if (interests.isEmpty()) {
                    interests.addAll(pref.getInterests());
                }
                if (style == null) {
                    style = pref.getTravelStyle();
                }
                if (budgetCurrency == null) {
                    budgetCurrency = pref.getPreferredCurrency();
                }
            }
        }

        if (p.tripId() != null && principal != null) {
            Trip trip = access.requireView(p.tripId(), principal);
            if (destinationId == null && trip.getDestination() != null) {
                destinationId = trip.getDestination().getId();
            }
            if (!trip.getInterests().isEmpty()) {
                interests.addAll(trip.getInterests());
            }
            if (trip.getTravelStyle() != null) {
                style = trip.getTravelStyle();
            }
            if (maxBudget == null && trip.getTotalBudget().signum() > 0) {
                // Remaining budget per traveller per day is a sensible per-activity ceiling
                BigDecimal remaining = trip.getTotalBudget().subtract(expenseRepository.sumByTrip(trip.getId()));
                int days = Math.max(1, trip.getDurationDays());
                maxBudget = remaining.max(BigDecimal.ZERO)
                        .divide(BigDecimal.valueOf((long) days * Math.max(1, trip.getTravellerCount())), 2, RoundingMode.HALF_UP);
                budgetCurrency = trip.getCurrency();
            }
        }

        if (destinationId != null && (lat == null || lng == null)) {
            Destination d = destinationService.find(destinationId);
            lat = d.getLatitude().doubleValue();
            lng = d.getLongitude().doubleValue();
        }

        final String currency = budgetCurrency == null ? "INR" : budgetCurrency;
        RecommendationEngine.Criteria criteria = new RecommendationEngine.Criteria(interests, style, maxBudget,
                currency, lat, lng, p.availableHours(), p.maxDistanceKm() == null ? (destinationId != null ? 150.0 : null) : p.maxDistanceKm());

        List<Activity> candidates = destinationId != null && lat == null
                ? activityRepository.findByDestinationIdOrderByNameAsc(destinationId)
                : activityRepository.findAllWithDestination();

        int limit = p.limit() == null ? 12 : Math.max(1, Math.min(p.limit(), 50));
        return candidates.stream()
                .map(a -> RecommendationEngine.score(a, criteria, act -> safeConvert(act, currency)))
                .flatMap(Optional::stream)
                .sorted(Comparator.comparingInt(RecommendationEngine.Scored::score).reversed()
                        .thenComparing(s -> s.activity().getId()))
                .limit(limit)
                .map(s -> new RecommendationDto(DtoMapper.toActivityDto(s.activity(), s.distanceKm()), s.score(), s.reasons()))
                .toList();
    }

    private BigDecimal safeConvert(Activity a, String currency) {
        if (a.getEstimatedCost() == null) {
            return null;
        }
        try {
            return currencyService.convert(a.getEstimatedCost(), a.getCurrency(), currency);
        } catch (Exception e) {
            return a.getEstimatedCost();
        }
    }
}
