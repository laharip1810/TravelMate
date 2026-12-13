package com.travelmate.dto;

import com.travelmate.entity.enums.PriceTier;
import com.travelmate.entity.enums.PropertyType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public final class HotelDtos {
    private HotelDtos() {
    }

    /** Indicative nightly price band for a tier. Not a quote. */
    public record PriceBand(BigDecimal min, BigDecimal max, String currency, String label) {
    }

    public record SearchLinks(String googleHotels, String googleMaps, String website) {
    }

    public record HotelDto(Long id, Long destinationId, String destinationName, String stateName, String name,
                           PropertyType propertyType, PriceTier priceTier, PriceBand priceBand, String area,
                           String address, String description, BigDecimal latitude, BigDecimal longitude,
                           List<String> amenities, String website, boolean userContributed, BigDecimal rating,
                           int reviewCount, SearchLinks links, String notice) {
    }

    public record HotelRequest(
            @NotNull Long destinationId,
            @NotBlank @Size(max = 200) String name,
            @NotNull PropertyType propertyType,
            @NotNull PriceTier priceTier,
            @Size(max = 200) String area,
            @Size(max = 300) String address,
            String description,
            @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
            @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
            List<String> amenities,
            @Size(max = 300) String website,
            @DecimalMin("0") BigDecimal estPriceMin,
            @DecimalMin("0") BigDecimal estPriceMax) {
    }
}
