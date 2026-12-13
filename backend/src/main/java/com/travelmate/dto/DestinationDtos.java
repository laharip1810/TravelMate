package com.travelmate.dto;

import com.travelmate.entity.enums.ActivityCategory;
import com.travelmate.entity.enums.RegionType;
import jakarta.validation.constraints.*;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

public final class DestinationDtos {
    private DestinationDtos() {
    }

    /** Google Maps URLs (no API key needed). */
    public record MapLinks(String openInMaps, String directions, String exploreNearby) implements Serializable {
    }

    public record StateDto(Long id, String code, String slug, String name, RegionType regionType, String capital,
                           String zone, BigDecimal latitude, BigDecimal longitude, String description,
                           String officialTourismWebsite, String wikipediaTitle, String heroImageUrl,
                           long destinationCount) implements Serializable {
    }

    public record DistrictDto(Long id, String name, String slug, long destinationCount) implements Serializable {
    }

    public record DestinationDto(Long id, String name, String slug, Long stateId, String stateName, String stateSlug,
                                 RegionType regionType, String district, String nearestTown, String country,
                                 String category, String description, BigDecimal latitude, BigDecimal longitude,
                                 boolean coordinatesApproximate, String mainImageUrl, String wikipediaTitle,
                                 String imageCredit, String bestSeason, Integer recommendedDurationDays,
                                 BigDecimal estimatedDailyBudget, String currency, boolean budgetIsEstimate,
                                 String budgetTier, int popularity, List<String> tags, BigDecimal rating,
                                 int reviewCount, boolean featured, MapLinks mapLinks) implements Serializable {
    }

    public record AttractionDto(Long id, Long destinationId, String name, ActivityCategory category,
                                String description, BigDecimal latitude, BigDecimal longitude, String openingHours,
                                String entryFee, String officialWebsite, String sourceName, MapLinks mapLinks)
            implements Serializable {
    }

    public record NearbyDto(DestinationDto destination, double distanceKm) implements Serializable {
    }

    public record DestinationDetailDto(DestinationDto destination, List<String> images, String travelTips,
                                       String openingHours, String entryFee, String officialWebsite,
                                       String sourceName, String sourceUrl, List<AttractionDto> attractions,
                                       List<NearbyDto> nearby, String dataNotice) {
    }

    public record StateDetailDto(StateDto state, List<DistrictDto> districts, List<DestinationDto> destinations,
                                 List<String> categories, List<DestinationDto> suggestedRoute, String routeNote,
                                 String routeMapUrl) {
    }

    public record CollectionDto(String key, String title, String subtitle, List<DestinationDto> destinations)
            implements Serializable {
    }

    /** Admin edit of a state / union territory. The 36 regions themselves (name, code, type) are fixed. */
    public record StateRequest(
            @Size(max = 120) String capital,
            @Size(max = 40) String zone,
            @Size(max = 4000) String description,
            @Size(max = 300) @Pattern(regexp = "^$|^https?://\\S+$", message = "must be an http(s) URL") String officialTourismWebsite,
            @Size(max = 200) String wikipediaTitle,
            @Size(max = 500) @Pattern(regexp = "^$|^https?://\\S+$", message = "must be an http(s) URL") String heroImageUrl,
            @DecimalMin("6") @DecimalMax("38") BigDecimal latitude,
            @DecimalMin("67") @DecimalMax("98") BigDecimal longitude) {
    }

    public record DestinationRequest(
            @NotBlank @Size(max = 160) String name,
            @NotNull Long stateId,
            @Size(max = 120) String district,
            @Size(max = 120) String nearestTown,
            @NotBlank @Size(max = 40) String category,
            String description,
            @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
            @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
            Boolean coordinatesApproximate,
            @Size(max = 500) String mainImageUrl,
            List<String> images,
            @Size(max = 300) String imageCredit,
            @Size(max = 200) String wikipediaTitle,
            @Size(max = 80) String bestSeason,
            @Min(1) @Max(60) Integer recommendedDurationDays,
            @NotNull @DecimalMin("0") BigDecimal estimatedDailyBudget,
            Boolean budgetIsEstimate,
            @Min(0) @Max(100) Integer popularity,
            List<String> tags,
            String travelTips,
            @Size(max = 300) String openingHours,
            @Size(max = 300) String entryFee,
            @Size(max = 300) String officialWebsite,
            @Size(max = 200) String sourceName,
            @Size(max = 500) String sourceUrl,
            Boolean featured) {
    }

    public record AttractionRequest(
            @NotNull Long destinationId,
            @NotBlank @Size(max = 200) String name,
            @NotNull ActivityCategory category,
            String description,
            @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
            @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
            @Size(max = 300) String openingHours,
            @Size(max = 300) String entryFee,
            @Size(max = 300) String officialWebsite,
            @Size(max = 200) String sourceName) {
    }

    public record ImportRowError(int row, String message) {
    }

    public record ImportResult(String entity, int created, int updated, int skipped, List<ImportRowError> errors) {
    }
}
