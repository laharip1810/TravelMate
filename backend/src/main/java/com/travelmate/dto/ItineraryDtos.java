package com.travelmate.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public final class ItineraryDtos {
    private ItineraryDtos() {
    }

    public record ItineraryItemRequest(
            @NotNull @Min(1) Integer dayNumber,
            @Size(max = 160) String title,
            @Size(max = 5000) String description,
            Long activityId,
            @Size(max = 200) String locationName,
            @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
            @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
            LocalTime startTime,
            LocalTime endTime,
            @DecimalMin("0") BigDecimal estimatedCost,
            @Pattern(regexp = "^[A-Z]{3}$") String currency,
            @Size(max = 2000) String notes) {
    }

    public record ConflictDto(Long itemId, String title, LocalTime startTime, LocalTime endTime) {
    }

    public record ItineraryItemDto(Long id, Long tripId, String tripName, int dayNumber, LocalDate date,
                                   int sortOrder, String title, String description, Long activityId,
                                   String activityName, String directionsUrl, String locationName, BigDecimal latitude,
                                   BigDecimal longitude, LocalTime startTime, LocalTime endTime,
                                   BigDecimal estimatedCost, String currency, String notes, boolean completed,
                                   List<Long> conflictsWith) {
    }

    public record ItineraryDayDto(int dayNumber, LocalDate date, List<ItineraryItemDto> items,
                                  BigDecimal estimatedTotal, boolean hasConflicts) {
    }

    public record ItineraryDto(Long tripId, String tripName, LocalDate startDate, LocalDate endDate,
                               String currency, List<ItineraryDayDto> days, int conflictCount) {
    }

    public record ItineraryMutationResponse(ItineraryItemDto item, List<ConflictDto> conflicts, String warning) {
    }

    public record ReorderEntry(@NotNull Long itemId, @NotNull @Min(1) Integer dayNumber,
                               @NotNull @Min(0) Integer sortOrder) {
    }

    public record ReorderRequest(@NotEmpty @Valid List<ReorderEntry> items) {
    }

    public record CompleteRequest(boolean completed) {
    }
}
