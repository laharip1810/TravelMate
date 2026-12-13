package com.travelmate.controller;

import com.travelmate.config.AppProperties;
import com.travelmate.dto.MiscDtos.*;
import com.travelmate.integration.gemini.GeminiClient;
import com.travelmate.repository.DestinationRepository;
import com.travelmate.repository.StateRepository;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.CurrencyService;
import com.travelmate.service.DashboardService;
import com.travelmate.service.DestinationService;
import com.travelmate.service.MapService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@Tag(name = "Dashboard, currency, maps & config")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MiscController {
    private final DashboardService dashboardService;
    private final CurrencyService currencyService;
    private final MapService mapService;
    private final GeminiClient geminiClient;
    private final StateRepository stateRepository;
    private final DestinationRepository destinationRepository;
    private final AppProperties props;

    @GetMapping("/dashboard")
    public DashboardDto dashboard(@AuthenticationPrincipal UserPrincipal user) {
        return dashboardService.dashboard(user);
    }

    @GetMapping("/currencies")
    public List<CurrencyDto> currencies() {
        return currencyService.currencies();
    }

    @GetMapping("/currencies/rates")
    public RatesDto rates(@RequestParam(defaultValue = "USD") String base) {
        return currencyService.rates(base);
    }

    @GetMapping("/currencies/convert")
    public ConversionDto convert(@RequestParam BigDecimal amount, @RequestParam String from, @RequestParam String to) {
        return currencyService.conversion(amount, from, to);
    }

    @GetMapping("/maps/distance")
    public DistanceDto distance(@RequestParam double fromLat, @RequestParam double fromLng,
                                @RequestParam double toLat, @RequestParam double toLng) {
        return mapService.distance(fromLat, fromLng, toLat, toLng);
    }

    @GetMapping("/maps/points")
    public List<MapPointDto> points(@RequestParam(required = false) Long destinationId,
                                    @RequestParam(required = false) String state) {
        return mapService.destinationPoints(destinationId, state);
    }

    @GetMapping("/trips/{tripId}/map/route")
    public TripRouteDto tripRoute(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId,
                                  @RequestParam(required = false) Integer day) {
        return mapService.tripRoute(tripId, day, user);
    }

    /** Public, non-secret configuration for the frontend. Never includes API keys. */
    @GetMapping("/config/public")
    public PublicConfigDto publicConfig() {
        return new PublicConfigDto(geminiClient.isConfigured(), props.getGemini().getModel(), props.getMaps().getTileUrl(),
                props.getMaps().getTileAttribution(), props.getReportingCurrency(), CurrencyService.SUPPORTED,
                stateRepository.count(), destinationRepository.count(), DestinationService.DATA_NOTICE);
    }
}
