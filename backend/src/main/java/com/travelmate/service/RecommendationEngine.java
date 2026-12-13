package com.travelmate.service;

import com.travelmate.entity.Activity;
import com.travelmate.entity.enums.ActivityCategory;
import com.travelmate.entity.enums.TravelStyle;
import com.travelmate.util.GeoUtils;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;

/**
 * Pure, deterministic scoring of activities (0-100) with human readable reasons.
 * Weights: interests 30, travel style 15, budget 15, rating/signature 15, destination popularity 10,
 * distance 10, time 5. Activities with unknown cost are never excluded; they simply earn no budget points.
 */
public final class RecommendationEngine {

    public record Criteria(Set<String> interests, TravelStyle travelStyle, BigDecimal maxBudget, String budgetCurrency,
                           Double refLat, Double refLng, Double availableHours, Double maxDistanceKm) {
    }

    public record Scored(Activity activity, int score, List<String> reasons, Double distanceKm) {
    }

    private RecommendationEngine() {
    }

    /**
     * @param priceConverter converts an activity's price into the criteria budget currency.
     * @return empty when the activity is excluded by a hard constraint (time or distance).
     */
    public static Optional<Scored> score(Activity a, Criteria c, Function<Activity, BigDecimal> priceConverter) {
        List<String> reasons = new ArrayList<>();
        double score = 0;

        Double distance = null;
        if (c.refLat() != null && c.refLng() != null) {
            distance = a.resolvedLatitude() == null ? null
                    : GeoUtils.haversineKm(c.refLat(), c.refLng(), a.resolvedLatitude().doubleValue(), a.resolvedLongitude().doubleValue());
            double max = c.maxDistanceKm() == null ? 200 : c.maxDistanceKm();
            if (distance != null && distance > max) {
                return Optional.empty();
            }
        }
        if (c.availableHours() != null && a.getDurationHours().doubleValue() > c.availableHours()) {
            return Optional.empty();
        }

        // Interests (30)
        Set<String> interests = normalise(c.interests());
        if (!interests.isEmpty()) {
            boolean catMatch = interests.contains(a.getCategory().name());
            long tagMatches = a.getTags().stream().map(t -> t.toUpperCase(Locale.ROOT)).filter(interests::contains).count();
            if (catMatch) {
                score += 25;
                reasons.add("Matches your interest in " + pretty(a.getCategory().name()));
            }
            if (tagMatches > 0) {
                score += Math.min(5, tagMatches * 3);
                if (!catMatch) {
                    reasons.add("Related to your interests");
                }
            }
        } else {
            score += 10;
        }

        // Travel style (15)
        TravelStyle style = c.travelStyle() == null ? TravelStyle.BALANCED : c.travelStyle();
        BigDecimal price = priceConverter.apply(a);
        double rating = a.getRating().doubleValue();
        ActivityCategory cat = a.getCategory();
        switch (style) {
            case BUDGET, BACKPACKER -> {
                if (price == null) {
                    score += 8;
                } else if (price.signum() == 0) {
                    score += 15;
                    reasons.add("Free - great for budget travel");
                } else if (c.maxBudget() != null && price.compareTo(c.maxBudget().multiply(BigDecimal.valueOf(0.3))) <= 0) {
                    score += 10;
                    reasons.add("Budget friendly");
                }
            }
            case LUXURY -> {
                if (rating >= 4.7 || (price != null && price.compareTo(BigDecimal.valueOf(5000)) >= 0)) {
                    score += 15;
                    reasons.add("Premium, top-rated experience");
                }
            }
            case ADVENTURE -> {
                if (cat == ActivityCategory.ADVENTURE || cat == ActivityCategory.NATURE) {
                    score += 15;
                    reasons.add("Fits your adventure travel style");
                }
            }
            case FAMILY -> {
                if (cat == ActivityCategory.FAMILY || cat == ActivityCategory.NATURE || cat == ActivityCategory.MUSEUMS
                        || cat == ActivityCategory.BEACHES) {
                    score += 15;
                    reasons.add("Family friendly");
                }
            }
            case RELAXED -> {
                if (cat == ActivityCategory.RELAXATION || cat == ActivityCategory.BEACHES || cat == ActivityCategory.NATURE) {
                    score += 15;
                    reasons.add("Relaxed pace");
                }
            }
            default -> score += 7;
        }

        // Budget (15)
        if (c.maxBudget() != null && price != null) {
            if (price.compareTo(c.maxBudget()) <= 0) {
                score += 15;
                if (price.signum() > 0) {
                    reasons.add("Within your budget");
                }
            }
        } else {
            score += 7;
        }

        // Rating or signature experience (15)
        if (a.getReviewCount() > 0) {
            score += Math.max(0, Math.min(15, (rating - 3.0) / 2.0 * 15));
            if (rating >= 4.5) {
                reasons.add("Highly rated by travellers (" + a.getRating().stripTrailingZeros().toPlainString() + "★)");
            }
        } else if (a.getAttraction() == null) {
            score += 12;
            reasons.add("Signature experience of " + a.getDestination().getName());
        } else {
            score += 6;
        }

        // Destination popularity (10)
        int popularity = a.getDestination() == null ? 50 : a.getDestination().getPopularity();
        score += Math.max(0, Math.min(10, popularity / 10.0));
        if (popularity >= 90) {
            reasons.add("In one of India's most visited destinations");
        }

        // Distance (10)
        if (distance != null) {
            if (distance <= 5) {
                score += 10;
                reasons.add(String.format(Locale.ROOT, "Close by (%.1f km straight-line)", distance));
            } else if (distance <= 20) {
                score += 7;
                reasons.add(String.format(Locale.ROOT, "%.0f km away (straight-line)", distance));
            } else if (distance <= 60) {
                score += 4;
            }
        } else {
            score += 5;
        }

        // Time (5)
        if (c.availableHours() != null) {
            score += 5;
            reasons.add("Fits in your available " + trim(c.availableHours()) + " hours");
        }

        if (price == null) {
            reasons.add("Cost varies - check locally");
        }
        if (reasons.isEmpty() || (reasons.size() == 1 && price == null)) {
            reasons.add(0, "Well-known stop in " + a.getDestination().getName());
        }
        return Optional.of(new Scored(a, (int) Math.round(Math.min(100, score)), reasons, distance));
    }

    private static Set<String> normalise(Set<String> in) {
        Set<String> out = new HashSet<>();
        if (in != null) {
            in.forEach(s -> {
                if (s != null && !s.isBlank()) {
                    out.add(s.trim().toUpperCase(Locale.ROOT));
                }
            });
        }
        return out;
    }

    private static String pretty(String s) {
        return s.charAt(0) + s.substring(1).toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static String trim(double d) {
        return d == Math.floor(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
