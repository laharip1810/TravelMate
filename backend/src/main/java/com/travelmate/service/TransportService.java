package com.travelmate.service;

import com.travelmate.dto.TransportDtos.*;
import com.travelmate.entity.TransportOption;
import com.travelmate.entity.enums.TransportType;
import com.travelmate.exception.ConflictException;
import com.travelmate.exception.NotFoundException;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.TransportOptionRepository;
import com.travelmate.util.GeoUtils;
import com.travelmate.util.MapLinks;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Transport planning helpers. TravelMate does not show schedules, seat availability or live fares:
 * it lists providers and builds pre-filled search links so travellers can check and book on the
 * provider's own site, then record the booking here.
 */
@Service
@RequiredArgsConstructor
public class TransportService {
    public static final String NOTICE = "TravelMate does not check schedules, seat availability or fares. "
            + "Use these links to search on the provider's site, then record your booking in TravelMate.";

    private final TransportOptionRepository repository;

    @Transactional(readOnly = true)
    public List<ProviderDto> providers(TransportType type) {
        return repository.findByActiveTrueOrderByTransportTypeAscNameAsc().stream()
                .filter(t -> type == null || t.getTransportType() == type)
                .map(DtoMapper::toProviderDto).toList();
    }

    @Transactional(readOnly = true)
    public RoutePlanDto plan(String from, String to, Double fromLat, Double fromLng, Double toLat, Double toLng) {
        String f = from.trim();
        String t = to.trim();
        Double km = fromLat != null && fromLng != null && toLat != null && toLng != null
                ? Math.round(GeoUtils.haversineKm(fromLat, fromLng, toLat, toLng) * 10) / 10.0 : null;
        String fq = MapLinks.label(f);
        String tq = MapLinks.label(t);
        List<RouteLink> links = new ArrayList<>();
        links.add(new RouteLink("Driving route in Google Maps", TransportType.RENTAL,
                MapLinks.directions(fq, tq, "driving"), "Road distance and live traffic come from Google Maps."));
        links.add(new RouteLink("Public transport in Google Maps", TransportType.LOCAL,
                MapLinks.directions(fq, tq, "transit"), "Transit coverage varies by region."));
        links.add(new RouteLink("Search flights on Google Flights", TransportType.FLIGHT,
                "https://www.google.com/travel/flights?q=" + URLEncoder.encode("Flights from " + f + " to " + t, StandardCharsets.UTF_8),
                "Check fares and timings with the airline or travel site before booking."));
        links.add(new RouteLink("Trains on IRCTC", TransportType.TRAIN, "https://www.irctc.co.in",
                "Search " + f + " to " + t + " on IRCTC (enter stations on the site)."));
        links.add(new RouteLink("Buses on redBus", TransportType.BUS, "https://www.redbus.in",
                "Search " + f + " to " + t + " on redBus (enter cities on the site)."));
        return new RoutePlanDto(f, t, km, links, providers(null), NOTICE);
    }

    @Transactional
    public ProviderDto create(ProviderRequest r) {
        if (repository.existsByNameIgnoreCase(r.name().trim())) {
            throw new ConflictException("DUPLICATE", "A provider with that name already exists");
        }
        TransportOption t = new TransportOption();
        apply(t, r);
        return DtoMapper.toProviderDto(repository.save(t));
    }

    @Transactional
    public ProviderDto update(Long id, ProviderRequest r) {
        TransportOption t = repository.findById(id).orElseThrow(() -> NotFoundException.of("Transport provider", id));
        apply(t, r);
        return DtoMapper.toProviderDto(t);
    }

    @Transactional
    public void delete(Long id) {
        TransportOption t = repository.findById(id).orElseThrow(() -> NotFoundException.of("Transport provider", id));
        repository.delete(t);
    }

    private static void apply(TransportOption t, ProviderRequest r) {
        t.setName(r.name().trim());
        t.setTransportType(r.transportType());
        t.setCoverage(r.coverage());
        t.setWebsite(DestinationService.blankToNull(r.website()));
        t.setNotes(r.notes());
        t.setActive(r.active() == null || r.active());
    }
}
