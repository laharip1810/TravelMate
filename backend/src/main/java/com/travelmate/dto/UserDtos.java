package com.travelmate.dto;

import com.travelmate.entity.enums.TravelStyle;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class UserDtos {
    private UserDtos() {
    }

    public record PreferenceDto(TravelStyle travelStyle, String preferredCurrency, List<String> interests,
                                String homeCity, boolean notificationsEnabled) {
    }

    public record UserDto(Long id, String fullName, String email, String phone, String bio, String homeState, String avatarUrl,
                          List<String> roles, boolean enabled, PreferenceDto preferences, LocalDateTime createdAt) {
    }

    public record UserSummary(Long id, String fullName, String email, String avatarUrl) {
    }

    public record UpdateProfileRequest(
            @NotBlank @Size(min = 2, max = 120) String fullName,
            @Size(max = 30) String phone,
            @Size(max = 500) String bio,
            TravelStyle travelStyle,
            @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be a 3-letter ISO code") String preferredCurrency,
            List<String> interests,
            @Size(max = 120) String homeCity,
            @Size(max = 80) String homeState,
            Boolean notificationsEnabled) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 72)
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "Password must contain letters and numbers")
            String newPassword) {
    }

    public record TravelHistoryDto(int completedTrips, int statesVisited, int destinationsVisited,
                                   List<TripDtos.TripDto> trips) {
    }
}
