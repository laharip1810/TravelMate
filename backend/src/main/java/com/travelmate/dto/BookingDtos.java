package com.travelmate.dto;

import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.BookingType;
import com.travelmate.entity.enums.ExpenseCategory;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class BookingDtos {
    private BookingDtos() {
    }

    public record BookingRecordDto(Long id, Long tripId, String tripName, Long hotelId, String hotelName,
                                   BookingType bookingType, BookingStatus status, String title, String providerName,
                                   String providerUrl, String referenceNumber, String fromLocation, String toLocation,
                                   LocalDateTime startAt, LocalDateTime endAt, int travellerCount, BigDecimal amount,
                                   String currency, String notes, Long itineraryItemId, Long expenseId,
                                   Long ownerId, String ownerName, LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record BookingRecordRequest(
            Long tripId,
            Long hotelId,
            @NotNull BookingType bookingType,
            BookingStatus status,
            @NotBlank @Size(max = 200) String title,
            @Size(max = 160) String providerName,
            @Size(max = 500) @Pattern(regexp = "^$|^https?://.+", message = "Provider link must start with http:// or https://")
            String providerUrl,
            @Size(max = 120) String referenceNumber,
            @Size(max = 200) String fromLocation,
            @Size(max = 200) String toLocation,
            LocalDateTime startAt,
            LocalDateTime endAt,
            @Min(1) @Max(100) Integer travellerCount,
            @DecimalMin("0") BigDecimal amount,
            @Pattern(regexp = "^[A-Z]{3}$") String currency,
            @Size(max = 4000) String notes) {
    }

    public record StatusRequest(@NotNull BookingStatus status) {
    }

    public record RecordExpenseRequest(ExpenseCategory category, Long paidByUserId) {
    }
}
