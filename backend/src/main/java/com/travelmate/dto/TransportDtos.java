package com.travelmate.dto;

import com.travelmate.entity.enums.TransportType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class TransportDtos {
    private TransportDtos() {
    }

    public record ProviderDto(Long id, String name, TransportType transportType, String coverage, String website,
                              String notes) {
    }

    public record ProviderRequest(@NotBlank @Size(max = 120) String name, @NotNull TransportType transportType,
                                  @Size(max = 200) String coverage, @Size(max = 300) String website,
                                  @Size(max = 1000) String notes, Boolean active) {
    }

    /** A pre-filled external search link. TravelMate does not check schedules, seats or fares. */
    public record RouteLink(String label, TransportType transportType, String url, String note) {
    }

    public record RoutePlanDto(String from, String to, Double straightLineKm, List<RouteLink> links,
                               List<ProviderDto> providers, String notice) {
    }
}
