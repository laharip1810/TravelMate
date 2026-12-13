package com.travelmate.dto;

import com.travelmate.entity.enums.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class MiscDtos {
    private MiscDtos() {
    }

    // ---- Notifications
    public record NotificationDto(Long id, NotificationType type, String title, String message, String link,
                                  String referenceType, Long referenceId, boolean read, LocalDateTime createdAt) {
    }

    public record CountDto(long count) {
    }

    // ---- Reviews
    public record ReviewRequest(@NotNull ReviewTargetType targetType, @NotNull Long targetId,
                                @NotNull @Min(1) @Max(5) Integer rating, @Size(max = 160) String title,
                                @Size(max = 3000) String body) {
    }

    public record ReviewUpdateRequest(@NotNull @Min(1) @Max(5) Integer rating, @Size(max = 160) String title,
                                      @Size(max = 3000) String body) {
    }

    public record ReviewDto(Long id, Long userId, String userName, String avatarUrl, ReviewTargetType targetType,
                            Long targetId, String targetName, int rating, String title, String body,
                            ReviewStatus status, LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record ReviewListResponse(List<ReviewDto> reviews, BigDecimal averageRating, long count) {
    }

    public record ReviewModerationRequest(@NotNull ReviewStatus status) {
    }

    // ---- Favourites
    public record FavouriteRequest(@NotNull FavouriteTargetType targetType, @NotNull Long targetId) {
    }

    public record FavouriteDto(Long id, FavouriteTargetType targetType, Long targetId, String name,
                               String imageUrl, String wikipediaTitle, String subtitle, String link,
                               LocalDateTime createdAt) {
    }

    // ---- Currency
    public record CurrencyDto(String code, String name, String symbol, int decimals) {
    }

    public record RatesDto(String base, Map<String, BigDecimal> rates, RateSource source,
                           LocalDateTime fetchedAt, String notice) {
    }

    public record RateRowDto(String currency, BigDecimal perUsd, RateSource source, LocalDateTime updatedAt) {
    }

    public record RateUpdateRequest(@NotBlank @Pattern(regexp = "^[A-Z]{3}$") String currency,
                                    @NotNull @DecimalMin(value = "0.00000001") BigDecimal perUsd) {
    }

    public record ConversionDto(String from, String to, BigDecimal amount, BigDecimal converted, BigDecimal rate,
                                RateSource source, LocalDateTime rateTimestamp, String notice) {
    }

    // ---- Maps
    public record DistanceDto(double fromLat, double fromLng, double toLat, double toLng, double straightLineKm,
                              String note) {
    }


    public record MapPointDto(String type, Long id, String name, double latitude, double longitude,
                              String subtitle, String link, Integer dayNumber, String directionsUrl) {
    }

    public record TripRouteDto(Long tripId, String routeUrl, int stops, String notice) {
    }

    // ---- Admin
    public record RoleUpdateRequest(@NotEmpty List<RoleName> roles) {
    }

    public record UserStatusRequest(@NotNull Boolean enabled) {
    }

    public record AdminDashboardDto(long totalUsers, long newUsersLast30Days, long totalTrips, long planningTrips,
                                    long upcomingTrips, long ongoingTrips, long completedTrips,
                                    long cancelledTrips, long totalBookingRecords, Map<String, Long> bookingStatuses,
                                    List<CommonDtos.NameCount> popularDestinations, long totalStates,
                                    long totalDestinations, long totalAttractions, long totalActivities,
                                    long totalHotels, long totalTransportProviders, long totalReviews,
                                    long totalAiConversations, List<CommonDtos.NameCount> destinationsPerState) {
    }

    public record MonthCount(String month, long count) {
    }

    public record AnalyticsDto(List<MonthCount> tripsPerMonth, List<MonthCount> signupsPerMonth,
                               List<CommonDtos.NameCount> tripsByStatus,
                               List<CommonDtos.NameCount> popularDestinations,
                               List<CommonDtos.NameCount> activityCategories,
                               List<CommonDtos.NameCount> bookingTypes,
                               List<CommonDtos.NameCount> expenseCategories) {
    }

    // ---- Dashboard
    public record DashboardDto(String greetingName, String homeCity, List<TripDtos.TripDto> upcomingTrips,
                               List<TripDtos.TripDto> ongoingTrips, List<TripDtos.TripDto> planningTrips,
                               long upcomingCount, long ongoingCount, long completedCount, long planningCount,
                               String reportingCurrency, BigDecimal totalBudget, BigDecimal totalSpent,
                               BigDecimal remaining, String rateNote,
                               List<BudgetSlice> budgetByTrip,
                               List<BookingDtos.BookingRecordDto> upcomingBookings,
                               List<ItineraryDtos.ItineraryItemDto> upcomingItinerary,
                               List<ActivityDtos.RecommendationDto> suggestedActivities,
                               List<DestinationDtos.DestinationDto> recommendedDestinations,
                               List<FavouriteDto> favourites,
                               List<NotificationDto> notifications, long unreadNotifications,
                               List<ActivityFeedItem> recentActivity,
                               List<GroupDtos.InvitationDto> pendingInvitations,
                               String aiSuggestion) {
    }

    public record BudgetSlice(Long tripId, String tripName, BigDecimal budget, BigDecimal spent, String currency) {
    }

    public record ActivityFeedItem(String kind, String title, String subtitle, String link, LocalDateTime at) {
    }

    public record PublicConfigDto(boolean geminiConfigured, String geminiModel, String tileUrl,
                                  String tileAttribution, String reportingCurrency, List<String> supportedCurrencies,
                                  long stateCount, long destinationCount, String dataNotice) {
    }
}
