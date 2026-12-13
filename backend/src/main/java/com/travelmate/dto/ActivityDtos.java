package com.travelmate.dto;

import com.travelmate.entity.enums.ActivityCategory;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public final class ActivityDtos {
    private ActivityDtos() {
    }

    public record ActivityDto(Long id, Long destinationId, String destinationName, String stateName, Long attractionId,
                              String name, String description, ActivityCategory category, BigDecimal latitude,
                              BigDecimal longitude, BigDecimal durationHours, BigDecimal estimatedCost,
                              String currency, boolean costIsEstimate, String bestTime, List<String> tags,
                              BigDecimal rating, int reviewCount, Double distanceKm, String imageTitle,
                              DestinationDtos.MapLinks mapLinks) {
    }

    public record ActivityRequest(
            @NotNull Long destinationId,
            Long attractionId,
            @NotBlank @Size(max = 200) String name,
            String description,
            @NotNull ActivityCategory category,
            @NotNull @DecimalMin("0.25") @DecimalMax("72") BigDecimal durationHours,
            @DecimalMin("0") BigDecimal estimatedCost,
            @Pattern(regexp = "^[A-Z]{3}$") String currency,
            @Size(max = 80) String bestTime,
            List<String> tags) {
    }

    public record RecommendationDto(ActivityDto activity, int score, List<String> reasons) {
    }

    public record DestinationRecommendationDto(DestinationDtos.DestinationDto destination, int score,
                                               List<String> reasons) {
    }
}
