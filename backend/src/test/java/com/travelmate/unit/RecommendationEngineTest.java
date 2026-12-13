package com.travelmate.unit;

import com.travelmate.entity.Activity;
import com.travelmate.entity.Destination;
import com.travelmate.entity.enums.ActivityCategory;
import com.travelmate.entity.enums.TravelStyle;
import com.travelmate.service.RecommendationEngine;
import com.travelmate.service.RecommendationEngine.Criteria;
import com.travelmate.service.RecommendationEngine.Scored;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class RecommendationEngineTest {

    private static Activity activity(long id, ActivityCategory cat, String price, String hours, String rating,
                                     int popularity, double lat, double lng, String... tags) {
        Destination d = new Destination();
        d.setId(1L);
        d.setName("North Goa");
        d.setPopularity(popularity);
        d.setLatitude(BigDecimal.valueOf(lat));
        d.setLongitude(BigDecimal.valueOf(lng));
        Activity a = new Activity();
        a.setId(id);
        a.setDestination(d);
        a.setName("Activity " + id);
        a.setCategory(cat);
        a.setEstimatedCost(price == null ? null : new BigDecimal(price));
        a.setCurrency("INR");
        a.setDurationHours(new BigDecimal(hours));
        a.setRating(new BigDecimal(rating));
        a.setReviewCount(10);
        a.setTags(new java.util.ArrayList<>(List.of(tags)));
        return a;
    }

    private static Criteria criteria(Set<String> interests, TravelStyle style, String budget, Double hours) {
        return new Criteria(interests, style, budget == null ? null : new BigDecimal(budget), "INR",
                15.49, 73.83, hours, 200.0);
    }

    @Test
    void interestMatchScoresHigherAndExplainsWhy() {
        Activity beach = activity(1, ActivityCategory.BEACHES, "0", "3", "4.5", 80, 15.55, 73.75, "beach");
        Activity museum = activity(2, ActivityCategory.MUSEUMS, "0", "3", "4.5", 80, 15.55, 73.75, "art");
        Criteria c = criteria(Set.of("BEACHES"), TravelStyle.BALANCED, "2000", null);
        Scored s1 = RecommendationEngine.score(beach, c, Activity::getEstimatedCost).orElseThrow();
        Scored s2 = RecommendationEngine.score(museum, c, Activity::getEstimatedCost).orElseThrow();
        assertThat(s1.score()).isGreaterThan(s2.score());
        assertThat(s1.reasons()).anyMatch(r -> r.contains("interest"));
    }

    @Test
    void excludesActivitiesLongerThanAvailableTime() {
        Activity longTrip = activity(1, ActivityCategory.NATURE, "500", "8", "4.6", 90, 15.5, 73.8);
        Optional<Scored> s = RecommendationEngine.score(longTrip, criteria(Set.of(), null, null, 3.0), Activity::getEstimatedCost);
        assertThat(s).isEmpty();
    }

    @Test
    void excludesActivitiesBeyondMaxDistance() {
        Activity far = activity(1, ActivityCategory.NATURE, "500", "2", "4.6", 90, 28.6, 77.2); // Delhi
        assertThat(RecommendationEngine.score(far, criteria(Set.of(), null, null, null), Activity::getEstimatedCost)).isEmpty();
    }

    @Test
    void budgetTravellersPreferFreeActivities() {
        Activity free = activity(1, ActivityCategory.SIGHTSEEING, "0", "2", "4.4", 70, 15.5, 73.8);
        Activity pricey = activity(2, ActivityCategory.SIGHTSEEING, "5000", "2", "4.4", 70, 15.5, 73.8);
        Criteria c = criteria(Set.of(), TravelStyle.BUDGET, "1000", null);
        int freeScore = RecommendationEngine.score(free, c, Activity::getEstimatedCost).orElseThrow().score();
        int priceyScore = RecommendationEngine.score(pricey, c, Activity::getEstimatedCost).orElseThrow().score();
        assertThat(freeScore).isGreaterThan(priceyScore);
    }

    @Test
    void scoreIsBoundedAndAlwaysHasAReason() {
        Activity a = activity(1, ActivityCategory.ADVENTURE, "100", "1", "5.0", 100, 15.49, 73.83, "adventure");
        Scored s = RecommendationEngine.score(a, criteria(Set.of("ADVENTURE"), TravelStyle.ADVENTURE, "5000", 4.0),
                Activity::getEstimatedCost).orElseThrow();
        assertThat(s.score()).isBetween(0, 100);
        assertThat(s.reasons()).isNotEmpty();
    }

    @Test
    void unknownCostIsNotExcludedAndIsExplained() {
        Activity a = activity(1, ActivityCategory.TEMPLES, null, "1.5", "0", 85, 15.49, 73.83);
        a.setReviewCount(0);
        Scored s = RecommendationEngine.score(a, criteria(Set.of("TEMPLES"), TravelStyle.BUDGET, "500", null),
                Activity::getEstimatedCost).orElseThrow();
        assertThat(s.reasons()).anyMatch(r -> r.contains("check locally"));
        assertThat(s.reasons()).anyMatch(r -> r.contains("interest"));
    }
}
