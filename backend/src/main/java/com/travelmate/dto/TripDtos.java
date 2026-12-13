package com.travelmate.dto;

import com.travelmate.entity.enums.MemberRole;
import com.travelmate.entity.enums.TravelStyle;
import com.travelmate.entity.enums.TripStatus;
import com.travelmate.entity.enums.TripVisibility;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class TripDtos {
    private TripDtos() {
    }

    public record TripRequest(
            @NotBlank @Size(max = 160) String name,
            Long destinationId,
            @Size(max = 160) String destinationName,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            @NotNull @Min(1) @Max(50) Integer travellerCount,
            @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal totalBudget,
            @NotBlank @Pattern(regexp = "^[A-Z]{3}$") String currency,
            TravelStyle travelStyle,
            List<String> interests,
            @Size(max = 5000) String notes,
            TripVisibility visibility,
            TripStatus status,
            @Size(max = 500) String coverImage) {
    }

    public record TripDto(Long id, String name, Long destinationId, String destinationName, String destinationSlug,
                          String stateName, String wikipediaTitle, BigDecimal latitude, BigDecimal longitude,
                          String coverImage,
                          LocalDate startDate, LocalDate endDate, int durationDays, int travellerCount,
                          BigDecimal totalBudget, String currency, TravelStyle travelStyle, List<String> interests,
                          String notes, TripVisibility visibility, TripStatus status, boolean archived,
                          Long ownerId, String ownerName, MemberRole myRole, long memberCount,
                          BigDecimal totalSpent, LocalDateTime createdAt) {
    }

    public record TripStatusRequest(@NotNull TripStatus status) {
    }
}
