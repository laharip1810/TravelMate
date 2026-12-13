package com.travelmate.service;

import com.travelmate.dto.MiscDtos.DistanceDto;
import com.travelmate.dto.MiscDtos.MapPointDto;
import com.travelmate.dto.MiscDtos.TripRouteDto;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.*;
import com.travelmate.security.UserPrincipal;
import com.travelmate.util.GeoUtils;
import com.travelmate.util.MapLinks;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Map data for Leaflet/OpenStreetMap plus Google Maps hand-off links. TravelMate does not compute
 * road routes itself: it shows straight-line distances and opens Google Maps for real navigation.
 */
@Service
@RequiredArgsConstructor
public class MapService {
    private final DestinationRepository destinationRepository;
    private final AttractionRepository attractionRepository;
    private final HotelRepository hotelRepository;
    private final ItineraryItemRepository itineraryRepository;
    private final BookingRecordRepository bookingRepository;
    private final TripAccessService access;
    private final DestinationService destinationService;

    public DistanceDto distance(double fromLat, double fromLng, double toLat, double toLng) {
        double km = GeoUtils.haversineKm(fromLat, fromLng, toLat, toLng);
        return new DistanceDto(fromLat, fromLng, toLat, toLng, Math.round(km * 100.0) / 100.0,
                "Straight-line distance (Haversine formula), not a road distance. Use \"Get directions\" for the real route.");
    }

    private static MapPointDto point(Destination d) {
        return new MapPointDto("DESTINATION", d.getId(), d.getName(), d.getLatitude().doubleValue(),
                d.getLongitude().doubleValue(), d.getCategory() + " · " + d.getStateName(),
                "/destinations/" + d.getSlug(), null, MapLinks.directions(DtoMapper.placeLabel(d)));
    }

    @Transactional(readOnly = true)
    public List<MapPointDto> destinationPoints(Long destinationId, String state) {
        List<MapPointDto> points = new ArrayList<>();
        if (destinationId == null) {
            Long stateId = DestinationService.blankToNull(state) == null ? null : destinationService.resolveState(state).getId();
            (stateId == null ? destinationRepository.findAllWithState() : destinationRepository.findByStateIdOrderByPopularityDesc(stateId))
                    .forEach(d -> points.add(point(d)));
            return points;
        }
        Destination d = destinationService.find(destinationId);
        points.add(point(d));
        for (Attraction a : attractionRepository.findByDestinationIdOrderBySortOrderAsc(destinationId)) {
            if (a.getLatitude() != null && a.getLongitude() != null) {
                points.add(new MapPointDto("ATTRACTION", a.getId(), a.getName(), a.getLatitude().doubleValue(),
                        a.getLongitude().doubleValue(), a.getCategory().name(), "/destinations/" + d.getSlug(), null,
                        MapLinks.directions(MapLinks.label(a.getName(), d.getName(), d.getStateName()))));
            }
        }
        for (Hotel h : hotelRepository.findByDestinationIdAndActiveTrueOrderByNameAsc(destinationId)) {
            if (h.getLatitude() != null && h.getLongitude() != null) {
                points.add(new MapPointDto("HOTEL", h.getId(), h.getName(), h.getLatitude().doubleValue(),
                        h.getLongitude().doubleValue(), h.getPropertyType().name(), "/app/stays/" + h.getId(), null,
                        MapLinks.directions(MapLinks.label(h.getName(), h.getArea(), d.getName()))));
            }
        }
        return points;
    }

    @Transactional(readOnly = true)
    public List<MapPointDto> tripPoints(Long tripId, UserPrincipal user) {
        Trip trip = access.requireView(tripId, user);
        List<MapPointDto> points = new ArrayList<>();
        if (trip.getDestination() != null) {
            points.add(point(trip.getDestination()));
        }
        for (ItineraryItem i : itineraryRepository.findByTripIdOrdered(tripId)) {
            if (i.getLatitude() != null && i.getLongitude() != null) {
                points.add(new MapPointDto("ITINERARY", i.getId(), i.getTitle(), i.getLatitude().doubleValue(),
                        i.getLongitude().doubleValue(), "Day " + i.getDayNumber()
                        + (i.getStartTime() != null ? " · " + i.getStartTime() : ""), "/app/trips/" + tripId + "/itinerary",
                        i.getDayNumber(), DtoMapper.toItineraryItemDto(i, List.of()).directionsUrl()));
            }
        }
        for (BookingRecord b : bookingRepository.findForTrip(tripId)) {
            Hotel h = b.getHotel();
            if (h != null && h.getLatitude() != null && b.getStatus() != BookingStatus.CANCELLED) {
                points.add(new MapPointDto("HOTEL", h.getId(), h.getName(), h.getLatitude().doubleValue(),
                        h.getLongitude().doubleValue(), "Stay · " + b.getStatus(), "/app/trips/" + tripId + "/bookings",
                        null, MapLinks.directions(MapLinks.label(h.getName(), h.getArea(), h.getDestination().getName()))));
            }
        }
        return points;
    }

    /** Google Maps multi-stop route for one itinerary day (or the whole trip when day is null). */
    @Transactional(readOnly = true)
    public TripRouteDto tripRoute(Long tripId, Integer day, UserPrincipal user) {
        Trip trip = access.requireView(tripId, user);
        List<String> stops = new ArrayList<>();
        for (ItineraryItem i : itineraryRepository.findByTripIdOrdered(tripId)) {
            if (day != null && i.getDayNumber() != day) {
                continue;
            }
            if (i.getLocationName() != null && !i.getLocationName().isBlank()) {
                String label = MapLinks.label(i.getLocationName(), trip.getDestinationName());
                if (stops.isEmpty() || !stops.get(stops.size() - 1).equals(label)) {
                    stops.add(label);
                }
            }
        }
        String url = MapLinks.route(stops);
        String notice = stops.size() > MapLinks.MAX_WAYPOINTS + 2
                ? "Google Maps links support a limited number of stops; only the first " + (MapLinks.MAX_WAYPOINTS + 1)
                + " and the last stop are included."
                : stops.isEmpty() ? "Add a location to itinerary items to build a route." : "Opens the route in Google Maps.";
        return new TripRouteDto(tripId, url, stops.size(), notice);
    }
}
