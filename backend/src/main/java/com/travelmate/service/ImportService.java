package com.travelmate.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelmate.dto.DestinationDtos.ImportResult;
import com.travelmate.dto.DestinationDtos.ImportRowError;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.ActivityCategory;
import com.travelmate.entity.enums.PriceTier;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.exception.BadRequestException;
import com.travelmate.repository.*;
import com.travelmate.util.CsvParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/**
 * Bulk import of catalogue data from CSV or JSON (Admin > Import). Rows are upserted:
 * destinations by (state, name), attractions and hotels by (destination, name).
 * Invalid rows are reported and skipped; valid rows are saved. Column names match the files in
 * database/seed and database/import-samples.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImportService {
    public static final int MAX_ROWS = 5000;
    public static final Set<String> ENTITIES = Set.of("destinations", "attractions", "hotels");

    private final DestinationRepository destinationRepository;
    private final StateRepository stateRepository;
    private final AttractionRepository attractionRepository;
    private final HotelRepository hotelRepository;
    private final DestinationService destinationService;
    private final ObjectMapper objectMapper;

    /** Parses CSV (header row) or JSON (array of objects) into string maps. */
    public List<Map<String, String>> parse(String content, String format) {
        String f = format == null ? "" : format.toLowerCase(Locale.ROOT);
        String trimmed = content.trim();
        if (f.equals("json") || (f.isEmpty() && trimmed.startsWith("["))) {
            try {
                JsonNode root = objectMapper.readTree(trimmed);
                if (!root.isArray()) {
                    throw new BadRequestException("INVALID_JSON", "JSON imports must be an array of objects");
                }
                List<Map<String, String>> rows = new ArrayList<>();
                for (JsonNode n : root) {
                    Map<String, String> m = new LinkedHashMap<>();
                    n.fields().forEachRemaining(e -> {
                        JsonNode v = e.getValue();
                        String value;
                        if (v.isArray()) {
                            List<String> parts = new ArrayList<>();
                            v.forEach(x -> parts.add(x.asText()));
                            value = String.join(";", parts);
                        } else {
                            value = v.isNull() ? "" : v.asText();
                        }
                        m.put(e.getKey().trim().toLowerCase(Locale.ROOT), value.trim());
                    });
                    rows.add(m);
                }
                return rows;
            } catch (BadRequestException e) {
                throw e;
            } catch (Exception e) {
                throw new BadRequestException("INVALID_JSON", "Could not read the JSON file: " + e.getMessage());
            }
        }
        try {
            return CsvParser.parseWithHeader(content);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("INVALID_CSV", e.getMessage());
        }
    }

    @Transactional
    public ImportResult importData(String entity, String content, String format, boolean dryRun) {
        String e = entity == null ? "" : entity.toLowerCase(Locale.ROOT);
        if (!ENTITIES.contains(e)) {
            throw new BadRequestException("UNKNOWN_ENTITY", "Import supports: " + String.join(", ", ENTITIES));
        }
        List<Map<String, String>> rows = parse(content, format);
        if (rows.isEmpty()) {
            throw new BadRequestException("EMPTY_FILE", "The file has no data rows");
        }
        if (rows.size() > MAX_ROWS) {
            throw new BadRequestException("TOO_MANY_ROWS", "Import at most " + MAX_ROWS + " rows per file");
        }
        int created = 0;
        int updated = 0;
        List<ImportRowError> errors = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            int rowNumber = i + 2; // header is row 1 in CSV
            try {
                boolean isNew = switch (e) {
                    case "destinations" -> destination(rows.get(i), dryRun);
                    case "attractions" -> attraction(rows.get(i), dryRun);
                    default -> hotel(rows.get(i), dryRun);
                };
                if (isNew) {
                    created++;
                } else {
                    updated++;
                }
            } catch (RuntimeException ex) {
                errors.add(new ImportRowError(rowNumber, ex.getMessage()));
            }
        }
        log.info("Import {} ({}): created={}, updated={}, errors={}", e, dryRun ? "dry run" : "saved", created, updated, errors.size());
        return new ImportResult(e, created, updated, errors.size(), errors);
    }

    // ------------------------------------------------------------------ row handlers

    private boolean destination(Map<String, String> r, boolean dryRun) {
        String name = required(r, "name");
        State state = stateOf(r);
        BigDecimal lat = decimal(r, "latitude", true);
        BigDecimal lng = decimal(r, "longitude", true);
        if (lat.doubleValue() < 6 || lat.doubleValue() > 37.5 || lng.doubleValue() < 68 || lng.doubleValue() > 97.5) {
            throw new IllegalArgumentException("Coordinates " + lat + "," + lng + " are outside India");
        }
        String category = required(r, "category");
        BigDecimal budget = decimal(r, "estimated_daily_budget", false);
        Integer days = integer(r, "recommended_duration_days");
        Integer popularity = integer(r, "popularity");
        if (popularity != null && (popularity < 0 || popularity > 100)) {
            throw new IllegalArgumentException("popularity must be between 0 and 100");
        }
        String website = url(r, "official_website");
        String image = url(r, "main_image_url");
        String sourceUrl = url(r, "source_url");

        Optional<Destination> existing = destinationRepository.findByStateIdOrderByPopularityDesc(state.getId()).stream()
                .filter(d -> d.getName().equalsIgnoreCase(name)).findFirst();
        if (dryRun) {
            return existing.isEmpty();
        }
        Destination d = existing.orElseGet(Destination::new);
        if (d.getId() == null) {
            String base = DestinationService.slugify(name);
            String slug = base;
            int n = 2;
            while (destinationRepository.existsBySlug(slug)) {
                slug = base + "-" + n++;
            }
            d.setSlug(slug);
        }
        d.setName(name);
        d.setState(state);
        d.setDistrict(destinationService.districtFor(state, r.get("district")));
        d.setNearestTown(blank(r.get("nearest_town")));
        d.setCategory(category);
        d.setDescription(blank(r.get("description")));
        d.setLatitude(lat);
        d.setLongitude(lng);
        d.setCoordinatesApproximate(!"false".equalsIgnoreCase(r.getOrDefault("coordinates_approximate", "true")));
        d.setBestSeason(blank(r.get("best_season")));
        d.setRecommendedDurationDays(days);
        d.setEstimatedDailyBudget(budget == null ? BigDecimal.valueOf(3000) : budget);
        d.setBudgetIsEstimate(true);
        d.setBudgetTier(d.getEstimatedDailyBudget().compareTo(BigDecimal.valueOf(2500)) <= 0 ? "BUDGET"
                : d.getEstimatedDailyBudget().compareTo(BigDecimal.valueOf(5000)) <= 0 ? "MID_RANGE" : "PREMIUM");
        d.setPopularity(popularity == null ? 50 : popularity);
        d.setTags(list(r.get("tags")));
        d.setWikipediaTitle(blank(r.get("wikipedia_title")));
        d.setMainImageUrl(image);
        d.setOfficialWebsite(website);
        d.setOpeningHours(blank(r.get("opening_hours")));
        d.setEntryFee(blank(r.get("entry_fee")));
        d.setSourceName(blank(r.get("source_name")) == null ? "Imported by an admin" : r.get("source_name"));
        d.setSourceUrl(sourceUrl);
        if (blank(r.get("travel_tips")) != null) {
            d.setTravelTips(r.get("travel_tips"));
        }
        Destination saved = destinationRepository.save(d);
        List<String> attractions = list(r.get("attractions"));
        int order = (int) attractionRepository.countByDestinationId(saved.getId());
        for (String a : attractions) {
            if (attractionRepository.findByDestinationIdAndNameIgnoreCase(saved.getId(), a).isEmpty()) {
                Attraction at = new Attraction();
                at.setDestination(saved);
                at.setName(a);
                at.setCategory(ActivityCategory.SIGHTSEEING);
                at.setSourceName(saved.getSourceName());
                at.setSortOrder(order++);
                attractionRepository.save(at);
            }
        }
        return existing.isEmpty();
    }

    private boolean attraction(Map<String, String> r, boolean dryRun) {
        Destination d = destinationOf(r);
        String name = required(r, "name");
        ActivityCategory category = enumValue(ActivityCategory.class, r.getOrDefault("category", "SIGHTSEEING"), "category");
        BigDecimal lat = decimal(r, "latitude", false);
        BigDecimal lng = decimal(r, "longitude", false);
        if ((lat == null) != (lng == null)) {
            throw new IllegalArgumentException("Provide both latitude and longitude, or neither");
        }
        String website = url(r, "official_website");
        Optional<Attraction> existing = attractionRepository.findByDestinationIdAndNameIgnoreCase(d.getId(), name);
        if (dryRun) {
            return existing.isEmpty();
        }
        Attraction a = existing.orElseGet(() -> {
            Attraction n = new Attraction();
            n.setDestination(d);
            n.setSortOrder((int) attractionRepository.countByDestinationId(d.getId()));
            return n;
        });
        a.setName(name);
        a.setCategory(category);
        a.setDescription(blank(r.get("description")));
        a.setLatitude(lat);
        a.setLongitude(lng);
        a.setOpeningHours(blank(r.get("opening_hours")));
        a.setEntryFee(blank(r.get("entry_fee")));
        a.setOfficialWebsite(website);
        a.setSourceName(blank(r.get("source_name")) == null ? "Imported by an admin" : r.get("source_name"));
        attractionRepository.save(a);
        return existing.isEmpty();
    }

    private boolean hotel(Map<String, String> r, boolean dryRun) {
        Destination d = destinationOf(r);
        String name = required(r, "name");
        PropertyType type = enumValue(PropertyType.class, r.getOrDefault("property_type", "HOTEL"), "property_type");
        PriceTier tier = enumValue(PriceTier.class, r.getOrDefault("price_tier", "MID_RANGE"), "price_tier");
        BigDecimal lat = decimal(r, "latitude", false);
        BigDecimal lng = decimal(r, "longitude", false);
        BigDecimal min = decimal(r, "est_price_min", false);
        BigDecimal max = decimal(r, "est_price_max", false);
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw new IllegalArgumentException("est_price_min is greater than est_price_max");
        }
        String website = url(r, "website");
        Optional<Hotel> existing = hotelRepository.findByDestinationIdAndActiveTrueOrderByNameAsc(d.getId()).stream()
                .filter(h -> h.getName().equalsIgnoreCase(name)).findFirst();
        if (dryRun) {
            return existing.isEmpty();
        }
        Hotel h = existing.orElseGet(Hotel::new);
        h.setDestination(d);
        h.setName(name);
        h.setPropertyType(type);
        h.setPriceTier(tier);
        h.setArea(blank(r.get("area")));
        h.setAddress(blank(r.get("address")));
        h.setDescription(blank(r.get("description")));
        h.setLatitude(lat);
        h.setLongitude(lng);
        h.setAmenities(list(r.get("amenities")));
        h.setWebsite(website);
        h.setEstPriceMin(min);
        h.setEstPriceMax(max);
        h.setSourceName(blank(r.get("source_name")) == null ? "Imported by an admin" : r.get("source_name"));
        hotelRepository.save(h);
        return existing.isEmpty();
    }

    // ------------------------------------------------------------------ field helpers

    private State stateOf(Map<String, String> r) {
        String code = blank(r.get("state_code"));
        String name = blank(r.get("state"));
        if (code != null) {
            return stateRepository.findByCodeIgnoreCase(code)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown state_code '" + code + "'"));
        }
        if (name != null) {
            return stateRepository.findByNameIgnoreCase(name)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown state '" + name + "'"));
        }
        throw new IllegalArgumentException("state_code (or state) is required");
    }

    private Destination destinationOf(Map<String, String> r) {
        String slug = blank(r.get("destination_slug"));
        if (slug != null) {
            return destinationRepository.findBySlug(slug)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown destination_slug '" + slug + "'"));
        }
        String name = blank(r.get("destination"));
        if (name == null) {
            throw new IllegalArgumentException("destination_slug (or destination + state_code) is required");
        }
        State state = stateOf(r);
        return destinationRepository.findByStateIdOrderByPopularityDesc(state.getId()).stream()
                .filter(d -> d.getName().equalsIgnoreCase(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown destination '" + name + "' in " + state.getName()));
    }

    static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    static String required(Map<String, String> r, String key) {
        String v = blank(r.get(key));
        if (v == null) {
            throw new IllegalArgumentException(key + " is required");
        }
        return v;
    }

    static BigDecimal decimal(Map<String, String> r, String key, boolean required) {
        String v = blank(r.get(key));
        if (v == null) {
            if (required) {
                throw new IllegalArgumentException(key + " is required");
            }
            return null;
        }
        try {
            BigDecimal b = new BigDecimal(v);
            if (!key.equals("latitude") && !key.equals("longitude") && b.signum() < 0) {
                throw new IllegalArgumentException(key + " cannot be negative");
            }
            return b;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a number, got '" + v + "'");
        }
    }

    static Integer integer(Map<String, String> r, String key) {
        String v = blank(r.get(key));
        if (v == null) {
            return null;
        }
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a whole number, got '" + v + "'");
        }
    }

    static String url(Map<String, String> r, String key) {
        String v = blank(r.get(key));
        if (v != null && !v.matches("^https?://\\S+$")) {
            throw new IllegalArgumentException(key + " must be an http(s) URL");
        }
        return v;
    }

    static List<String> list(String v) {
        List<String> out = new ArrayList<>();
        if (v == null) {
            return out;
        }
        for (String p : v.split(";")) {
            if (!p.isBlank()) {
                out.add(p.trim());
            }
        }
        return out;
    }

    static <E extends Enum<E>> E enumValue(Class<E> type, String raw, String key) {
        String v = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        try {
            return Enum.valueOf(type, v);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(key + " must be one of " + Arrays.toString(type.getEnumConstants()));
        }
    }
}
