package com.travelmate.util;

import com.travelmate.dto.DestinationDtos;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Builds Google Maps URLs (Maps URLs API, https://developers.google.com/maps/documentation/urls/get-started).
 * These links open Google Maps in the browser or app and need no API key or billing account.
 */
public final class MapLinks {
    public static final String BASE = "https://www.google.com/maps";
    /** The Maps URLs API accepts a limited number of waypoints. */
    public static final int MAX_WAYPOINTS = 8;

    private MapLinks() {
    }

    static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    /** "Name, Context, India" without blanks or repeated parts. */
    public static String label(String name, String... context) {
        StringBuilder sb = new StringBuilder(name == null ? "" : name.trim());
        for (String c : context) {
            if (c != null && !c.isBlank() && !sb.toString().toLowerCase().contains(c.trim().toLowerCase())) {
                sb.append(", ").append(c.trim());
            }
        }
        if (!sb.toString().toLowerCase().endsWith("india")) {
            sb.append(", India");
        }
        return sb.toString();
    }

    public static String search(String query) {
        return BASE + "/search/?api=1&query=" + enc(query);
    }

    public static String searchAt(BigDecimal lat, BigDecimal lng) {
        return BASE + "/search/?api=1&query=" + lat.toPlainString() + "," + lng.toPlainString();
    }

    /** Directions from the user's current location (origin omitted on purpose). */
    public static String directions(String destination) {
        return BASE + "/dir/?api=1&destination=" + enc(destination);
    }

    public static String directions(String origin, String destination, String travelMode) {
        StringBuilder sb = new StringBuilder(BASE + "/dir/?api=1");
        if (origin != null && !origin.isBlank()) {
            sb.append("&origin=").append(enc(origin));
        }
        sb.append("&destination=").append(enc(destination));
        if (travelMode != null) {
            sb.append("&travelmode=").append(travelMode);
        }
        return sb.toString();
    }

    /** Multi-stop route. Extra stops beyond {@link #MAX_WAYPOINTS} are dropped (the caller should say so). */
    public static String route(List<String> stops) {
        List<String> clean = stops.stream().filter(Objects::nonNull).filter(s -> !s.isBlank()).toList();
        if (clean.isEmpty()) {
            return null;
        }
        if (clean.size() == 1) {
            return directions(clean.get(0));
        }
        String origin = clean.get(0);
        String destination = clean.get(clean.size() - 1);
        List<String> middle = clean.subList(1, clean.size() - 1);
        if (middle.size() > MAX_WAYPOINTS) {
            middle = middle.subList(0, MAX_WAYPOINTS);
        }
        StringBuilder sb = new StringBuilder(BASE + "/dir/?api=1&origin=").append(enc(origin))
                .append("&destination=").append(enc(destination));
        if (!middle.isEmpty()) {
            sb.append("&waypoints=").append(middle.stream().map(MapLinks::enc).collect(Collectors.joining("%7C")));
        }
        return sb.toString();
    }

    public static String nearby(String what, String placeLabel) {
        return search(what + " near " + placeLabel);
    }

    public static DestinationDtos.MapLinks forPlace(String placeLabel) {
        return new DestinationDtos.MapLinks(search(placeLabel), directions(placeLabel),
                nearby("tourist attractions", placeLabel));
    }
}
