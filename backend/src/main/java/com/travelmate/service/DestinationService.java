package com.travelmate.service;

import com.travelmate.dto.ActivityDtos.DestinationRecommendationDto;
import com.travelmate.dto.CommonDtos.PageResponse;
import com.travelmate.dto.DestinationDtos.*;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.RegionType;
import com.travelmate.entity.enums.TravelStyle;
import com.travelmate.exception.BadRequestException;
import com.travelmate.exception.ConflictException;
import com.travelmate.exception.NotFoundException;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.*;
import com.travelmate.repository.spec.SearchSpecs;
import com.travelmate.util.GeoUtils;
import com.travelmate.util.MapLinks;
import com.travelmate.util.SeasonUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.Month;
import java.util.*;
import java.util.stream.Collectors;

/** Destination explorer: states and union territories, districts, destinations, attractions. */
@Service
@RequiredArgsConstructor
public class DestinationService {
    public static final String DATA_NOTICE = "Destination information comes from TravelMate's curated demo dataset. "
            + "Coordinates are approximate and budgets are estimates. Opening hours, entry fees and access rules "
            + "change: check the official source before you travel.";

    private final DestinationRepository destinationRepository;
    private final StateRepository stateRepository;
    private final DistrictRepository districtRepository;
    private final AttractionRepository attractionRepository;

    public static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    public static String slugify(String s) {
        String n = Normalizer.normalize(s, Normalizer.Form.NFKD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    // ------------------------------------------------------------------ search

    public record SearchParams(String q, String state, Long districtId, String category, BigDecimal minBudget,
                               BigDecimal maxBudget, Integer month, Integer maxDays, TravelStyle travelStyle,
                               String sort, String direction, int page, int size) {
    }

    @Transactional(readOnly = true)
    public PageResponse<DestinationDto> search(SearchParams p) {
        Long stateId = null;
        if (blankToNull(p.state()) != null) {
            stateId = resolveState(p.state()).getId();
        }
        List<Destination> list = destinationRepository.findAll(SearchSpecs.destinations(blankToNull(p.q()), stateId,
                p.districtId(), blankToNull(p.category()), p.minBudget(), p.maxBudget()),
                PageRequest.of(0, 5000)).getContent();
        Month month = p.month() == null ? null : Month.of(Math.min(12, Math.max(1, p.month())));
        List<Destination> filtered = list.stream()
                .filter(d -> month == null || SeasonUtils.inSeason(d.getBestSeason(), month))
                .filter(d -> p.maxDays() == null || d.getRecommendedDurationDays() == null
                        || d.getRecommendedDurationDays() <= p.maxDays())
                .filter(d -> p.travelStyle() == null || fitsStyle(d, p.travelStyle()))
                .sorted(comparator(p.sort(), p.direction()))
                .toList();
        int size = Math.min(Math.max(p.size(), 1), 60);
        int page = Math.max(p.page(), 0);
        int from = Math.min(page * size, filtered.size());
        int to = Math.min(from + size, filtered.size());
        int totalPages = (int) Math.ceil(filtered.size() / (double) size);
        List<DestinationDto> content = filtered.subList(from, to).stream().map(DtoMapper::toDestinationDto).toList();
        return new PageResponse<>(content, page, size, filtered.size(), totalPages, to >= filtered.size());
    }

    static Comparator<Destination> comparator(String sort, String direction) {
        String s = sort == null ? "popularity" : sort;
        Comparator<Destination> c = switch (s) {
            case "budget", "cost" -> Comparator.comparing(Destination::getEstimatedDailyBudget);
            case "name" -> Comparator.comparing(Destination::getName, String.CASE_INSENSITIVE_ORDER);
            case "duration" -> Comparator.comparing(d -> d.getRecommendedDurationDays() == null ? 99 : d.getRecommendedDurationDays());
            default -> Comparator.comparingInt(Destination::getPopularity).reversed();
        };
        if ("desc".equalsIgnoreCase(direction) && !"popularity".equals(s)) {
            c = c.reversed();
        } else if ("asc".equalsIgnoreCase(direction) && "popularity".equals(s)) {
            c = c.reversed();
        }
        return c.thenComparing(Destination::getId);
    }

    /** Simple, explainable mapping from travel style to destination traits. */
    static boolean fitsStyle(Destination d, TravelStyle style) {
        String cat = d.getCategory();
        String tier = d.getBudgetTier() == null ? "" : d.getBudgetTier();
        return switch (style) {
            case BUDGET, BACKPACKER -> !"PREMIUM".equals(tier);
            case LUXURY -> !"BUDGET".equals(tier);
            case ADVENTURE -> Set.of("Adventure", "Wildlife", "Nature", "Desert", "Waterfall").contains(cat)
                    || d.getTags().stream().anyMatch(t -> t.contains("trek") || t.contains("rafting") || t.contains("paragliding"));
            case FAMILY -> Set.of("City", "Beach", "Hill Station", "Wildlife", "Lake", "Backwaters", "Heritage").contains(cat);
            case RELAXED -> Set.of("Beach", "Backwaters", "Hill Station", "Lake", "Island", "Spiritual").contains(cat);
            case BALANCED -> true;
        };
    }

    // ------------------------------------------------------------------ details

    @Transactional(readOnly = true)
    public DestinationDto get(Long id) {
        return DtoMapper.toDestinationDto(find(id));
    }

    public Destination find(Long id) {
        return destinationRepository.findWithStateById(id).orElseThrow(() -> NotFoundException.of("Destination", id));
    }

    @Transactional(readOnly = true)
    public DestinationDetailDto detail(String idOrSlug) {
        Destination d = idOrSlug.matches("\\d+") ? find(Long.parseLong(idOrSlug))
                : destinationRepository.findBySlug(idOrSlug)
                .orElseThrow(() -> new NotFoundException("Destination not found: " + idOrSlug));
        List<AttractionDto> attractions = attractionRepository.findByDestinationIdOrderBySortOrderAsc(d.getId())
                .stream().map(DtoMapper::toAttractionDto).toList();
        return new DestinationDetailDto(DtoMapper.toDestinationDto(d), new ArrayList<>(d.getImages()),
                d.getTravelTips(), d.getOpeningHours(), d.getEntryFee(), d.getOfficialWebsite(), d.getSourceName(),
                d.getSourceUrl(), attractions, nearby(d, 160, 6), DATA_NOTICE);
    }

    @Transactional(readOnly = true)
    public List<NearbyDto> nearby(Long id, double radiusKm, int limit) {
        return nearby(find(id), radiusKm, limit);
    }

    private List<NearbyDto> nearby(Destination d, double radiusKm, int limit) {
        double lat = d.getLatitude().doubleValue();
        double lng = d.getLongitude().doubleValue();
        return destinationRepository.findAllWithState().stream()
                .filter(o -> !o.getId().equals(d.getId()))
                .map(o -> new NearbyDto(DtoMapper.toDestinationDto(o),
                        Math.round(GeoUtils.haversineKm(lat, lng, o.getLatitude().doubleValue(), o.getLongitude().doubleValue()) * 10) / 10.0))
                .filter(n -> n.distanceKm() <= radiusKm)
                .sorted(Comparator.comparingDouble(NearbyDto::distanceKm))
                .limit(Math.max(1, Math.min(limit, 30)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AttractionDto> attractions(Long destinationId) {
        find(destinationId);
        return attractionRepository.findByDestinationIdOrderBySortOrderAsc(destinationId).stream()
                .map(DtoMapper::toAttractionDto).toList();
    }

    // ------------------------------------------------------------------ states & districts

    public State resolveState(String idCodeOrSlug) {
        String v = idCodeOrSlug.trim();
        Optional<State> s = v.matches("\\d+") ? stateRepository.findById(Long.parseLong(v))
                : stateRepository.findBySlug(v.toLowerCase(Locale.ROOT))
                .or(() -> stateRepository.findByCodeIgnoreCase(v))
                .or(() -> stateRepository.findByNameIgnoreCase(v));
        return s.orElseThrow(() -> new NotFoundException("State or union territory not found: " + v));
    }

    private Map<Long, Long> countsPerState() {
        Map<Long, Long> m = new HashMap<>();
        for (Object[] row : destinationRepository.countPerState()) {
            if (row[0] != null) {
                m.put((Long) row[0], (Long) row[1]);
            }
        }
        return m;
    }

    @Transactional(readOnly = true)
    public List<StateDto> states(RegionType type) {
        Map<Long, Long> counts = countsPerState();
        return stateRepository.findAllByOrderByNameAsc().stream()
                .filter(s -> type == null || s.getRegionType() == type)
                .map(s -> DtoMapper.toStateDto(s, counts.getOrDefault(s.getId(), 0L))).toList();
    }

    @Transactional
    public StateDto updateState(Long id, StateRequest r) {
        State s = stateRepository.findById(id).orElseThrow(() -> NotFoundException.of("State", id));
        s.setCapital(trimToNull(r.capital()));
        s.setZone(trimToNull(r.zone()));
        s.setDescription(trimToNull(r.description()));
        s.setOfficialTourismWebsite(trimToNull(r.officialTourismWebsite()));
        s.setWikipediaTitle(trimToNull(r.wikipediaTitle()));
        s.setHeroImageUrl(trimToNull(r.heroImageUrl()));
        if (r.latitude() != null && r.longitude() != null) {
            s.setLatitude(r.latitude());
            s.setLongitude(r.longitude());
        }
        State saved = stateRepository.save(s);
        return DtoMapper.toStateDto(saved, countsPerState().getOrDefault(saved.getId(), 0L));
    }

    private static String trimToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    @Transactional(readOnly = true)
    public StateDetailDto state(String idCodeOrSlug) {
        State s = resolveState(idCodeOrSlug);
        List<Destination> dests = destinationRepository.findByStateIdOrderByPopularityDesc(s.getId());
        Map<String, Long> perDistrict = dests.stream().filter(d -> d.getDistrict() != null)
                .collect(Collectors.groupingBy(d -> d.getDistrict().getName(), Collectors.counting()));
        List<DistrictDto> districts = districtRepository.findByStateIdOrderByNameAsc(s.getId()).stream()
                .map(d -> new DistrictDto(d.getId(), d.getName(), d.getSlug(), perDistrict.getOrDefault(d.getName(), 0L)))
                .toList();
        List<String> categories = dests.stream().map(Destination::getCategory).distinct().sorted().toList();
        List<Destination> route = suggestedRoute(dests, 6);
        String routeUrl = route.size() >= 2 ? MapLinks.route(route.stream().map(DtoMapper::placeLabel).toList()) : null;
        return new StateDetailDto(DtoMapper.toStateDto(s, dests.size()), districts,
                dests.stream().map(DtoMapper::toDestinationDto).toList(), categories,
                route.stream().map(DtoMapper::toDestinationDto).toList(),
                "Suggested by TravelMate: the most popular places in this region, ordered to keep straight-line "
                        + "distances short. Check road conditions, permits and travel times before you go.",
                routeUrl);
    }

    /** Greedy nearest-neighbour ordering of the most popular destinations, starting with the most popular. */
    static List<Destination> suggestedRoute(List<Destination> byPopularity, int max) {
        List<Destination> pool = new ArrayList<>(byPopularity.subList(0, Math.min(max, byPopularity.size())));
        List<Destination> route = new ArrayList<>();
        if (pool.isEmpty()) {
            return route;
        }
        Destination current = pool.remove(0);
        route.add(current);
        while (!pool.isEmpty()) {
            Destination from = current;
            Destination next = pool.stream().min(Comparator.comparingDouble(o -> GeoUtils.haversineKm(
                    from.getLatitude().doubleValue(), from.getLongitude().doubleValue(),
                    o.getLatitude().doubleValue(), o.getLongitude().doubleValue()))).orElseThrow();
            pool.remove(next);
            route.add(next);
            current = next;
        }
        return route;
    }

    @Transactional(readOnly = true)
    public List<DistrictDto> districts(String state) {
        State s = resolveState(state);
        return districtRepository.findByStateIdOrderByNameAsc(s.getId()).stream()
                .map(d -> new DistrictDto(d.getId(), d.getName(), d.getSlug(), 0)).toList();
    }

    @Transactional(readOnly = true)
    public List<String> categories() {
        return destinationRepository.findDistinctCategories();
    }

    // ------------------------------------------------------------------ discovery

    @Transactional(readOnly = true)
    public List<DestinationDto> featured() {
        return destinationRepository.findTop12ByFeaturedTrueOrderByPopularityDesc().stream()
                .map(DtoMapper::toDestinationDto).toList();
    }

    @Transactional(readOnly = true)
    public List<CollectionDto> collections() {
        List<Destination> all = destinationRepository.findAllWithState();
        Month now = LocalDate.now().getMonth();
        List<CollectionDto> out = new ArrayList<>();
        out.add(collection("in-season", "In season this month",
                "Places whose usual best season includes " + now.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH),
                all.stream().filter(d -> !SeasonUtils.months(d.getBestSeason()).isEmpty()
                        && SeasonUtils.inSeason(d.getBestSeason(), now))));
        out.add(collection("hills", "Hill stations", "Cool air, tea gardens and mountain views",
                all.stream().filter(d -> "Hill Station".equals(d.getCategory()))));
        out.add(collection("coast", "Beaches & islands", "From Goa to the Andamans and Lakshadweep",
                all.stream().filter(d -> Set.of("Beach", "Island").contains(d.getCategory()))));
        out.add(collection("heritage", "UNESCO & heritage", "Forts, temples and ancient capitals",
                all.stream().filter(d -> d.getTags().contains("unesco"))));
        out.add(collection("wild", "Wildlife & national parks", "Tigers, rhinos, lions and mangroves",
                all.stream().filter(d -> "Wildlife".equals(d.getCategory()))));
        out.add(collection("northeast", "The Northeast", "Living root bridges, monasteries and river islands",
                all.stream().filter(d -> d.getState() != null && "Northeast".equals(d.getState().getZone()))));
        out.add(collection("spiritual", "Pilgrimage & spiritual", "Temples, ghats, gurdwaras and monasteries",
                all.stream().filter(d -> Set.of("Pilgrimage", "Spiritual").contains(d.getCategory()))));
        return out;
    }

    private static CollectionDto collection(String key, String title, String subtitle,
                                            java.util.stream.Stream<Destination> stream) {
        return new CollectionDto(key, title, subtitle, stream
                .sorted(Comparator.comparingInt(Destination::getPopularity).reversed().thenComparing(Destination::getId))
                .limit(10).map(DtoMapper::toDestinationDto).toList());
    }

    /**
     * Destination recommendations using interests, travel style, budget, available days and month.
     * Returns explainable reasons with every result.
     */
    @Transactional(readOnly = true)
    public List<DestinationRecommendationDto> recommend(Set<String> interests, TravelStyle style,
                                                        BigDecimal dailyBudget, Integer days, Integer month,
                                                        String homeState, int limit) {
        Set<String> wanted = interests == null ? Set.of()
                : interests.stream().map(s -> s.toUpperCase(Locale.ROOT)).collect(Collectors.toSet());
        Month m = month == null ? null : Month.of(Math.min(12, Math.max(1, month)));
        return destinationRepository.findAllWithState().stream().map(d -> {
            int score = 0;
            List<String> reasons = new ArrayList<>();
            Set<String> traits = traits(d);
            Set<String> hit = new TreeSet<>(wanted);
            hit.retainAll(traits);
            if (!hit.isEmpty()) {
                score += Math.min(35, 20 + 5 * hit.size());
                reasons.add("Matches your interest in " + hit.stream().map(DestinationService::pretty)
                        .collect(Collectors.joining(", ")).toLowerCase(Locale.ROOT));
            }
            if (style != null && fitsStyle(d, style)) {
                score += 15;
                reasons.add("Suits a " + pretty(style.name()).toLowerCase(Locale.ROOT) + " travel style");
            }
            if (dailyBudget != null) {
                if (d.getEstimatedDailyBudget().compareTo(dailyBudget) <= 0) {
                    score += 15;
                    reasons.add("Estimated daily cost fits your budget");
                } else {
                    score -= 10;
                }
            }
            if (days != null && d.getRecommendedDurationDays() != null) {
                if (d.getRecommendedDurationDays() <= days) {
                    score += 10;
                    reasons.add("Can be explored in " + d.getRecommendedDurationDays() + " day"
                            + (d.getRecommendedDurationDays() > 1 ? "s" : ""));
                } else {
                    score -= 5;
                }
            }
            if (m != null && !SeasonUtils.months(d.getBestSeason()).isEmpty()) {
                if (SeasonUtils.inSeason(d.getBestSeason(), m)) {
                    score += 15;
                    reasons.add("Good season to visit (" + d.getBestSeason() + ")");
                } else {
                    score -= 15;
                }
            }
            if (homeState != null && d.getState() != null && d.getState().getName().equalsIgnoreCase(homeState)) {
                score += 5;
                reasons.add("Close to home in " + d.getState().getName());
            }
            score += d.getPopularity() / 10;
            if (reasons.isEmpty()) {
                reasons.add("One of the better-known places in " + d.getStateName());
            }
            return new DestinationRecommendationDto(DtoMapper.toDestinationDto(d), Math.max(0, Math.min(100, score)), reasons);
        }).sorted(Comparator.comparingInt(DestinationRecommendationDto::score).reversed()
                .thenComparing(r -> r.destination().id())).limit(Math.max(1, Math.min(limit, 30))).toList();
    }

    /** Activity-style traits of a destination, used to match user interests. */
    static Set<String> traits(Destination d) {
        Set<String> t = new HashSet<>();
        switch (d.getCategory()) {
            case "Beach", "Island" -> t.addAll(List.of("BEACHES", "RELAXATION"));
            case "Heritage" -> t.addAll(List.of("HERITAGE", "MUSEUMS", "SIGHTSEEING"));
            case "Pilgrimage", "Spiritual" -> t.addAll(List.of("TEMPLES", "CULTURAL"));
            case "Wildlife" -> t.addAll(List.of("WILDLIFE", "NATURE", "FAMILY"));
            case "Hill Station" -> t.addAll(List.of("NATURE", "SIGHTSEEING", "RELAXATION", "FAMILY"));
            case "Adventure", "Desert" -> t.addAll(List.of("ADVENTURE", "NATURE"));
            case "Backwaters", "Lake" -> t.addAll(List.of("RELAXATION", "NATURE"));
            case "Waterfall", "Nature" -> t.add("NATURE");
            case "City" -> t.addAll(List.of("FOOD", "SHOPPING", "MUSEUMS", "SIGHTSEEING"));
            case "Cultural" -> t.addAll(List.of("CULTURAL", "SHOPPING"));
            default -> t.add("SIGHTSEEING");
        }
        for (String tag : d.getTags()) {
            String l = tag.toLowerCase(Locale.ROOT);
            if (l.contains("food") || l.contains("biryani")) t.add("FOOD");
            if (l.contains("trek") || l.contains("rafting") || l.contains("paragliding") || l.contains("ski")) t.add("ADVENTURE");
            if (l.contains("temple") || l.contains("jyotirlinga")) t.add("TEMPLES");
            if (l.contains("museum")) t.add("MUSEUMS");
            if (l.contains("shopping") || l.contains("market")) t.add("SHOPPING");
            if (l.contains("unesco") || l.contains("fort") || l.contains("palace")) t.add("HERITAGE");
            if (l.contains("tiger") || l.contains("safari") || l.contains("birds")) t.add("WILDLIFE");
        }
        return t;
    }

    private static String pretty(String s) {
        return s.charAt(0) + s.substring(1).toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    // ------------------------------------------------------------------ admin CRUD

    @Transactional
    public DestinationDto create(DestinationRequest req) {
        Destination d = new Destination();
        String base = slugify(req.name());
        String slug = base;
        int i = 2;
        while (destinationRepository.existsBySlug(slug)) {
            slug = base + "-" + i++;
        }
        d.setSlug(slug);
        apply(d, req);
        return DtoMapper.toDestinationDto(destinationRepository.save(d));
    }

    @Transactional
    public DestinationDto update(Long id, DestinationRequest req) {
        Destination d = find(id);
        apply(d, req);
        return DtoMapper.toDestinationDto(destinationRepository.save(d));
    }

    @Transactional
    public void delete(Long id) {
        Destination d = find(id);
        try {
            destinationRepository.delete(d);
            destinationRepository.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new ConflictException("IN_USE", "This destination is referenced by other records and cannot be deleted");
        }
    }

    District districtFor(State state, String name) {
        if (blankToNull(name) == null) {
            return null;
        }
        return districtRepository.findByStateIdAndNameIgnoreCase(state.getId(), name.trim()).orElseGet(() -> {
            District nd = new District();
            nd.setState(state);
            nd.setName(name.trim());
            nd.setSlug(slugify(name));
            return districtRepository.save(nd);
        });
    }

    private void apply(Destination d, DestinationRequest r) {
        State state = stateRepository.findById(r.stateId()).orElseThrow(() -> NotFoundException.of("State", r.stateId()));
        if (r.latitude().doubleValue() < 6 || r.latitude().doubleValue() > 37.5
                || r.longitude().doubleValue() < 68 || r.longitude().doubleValue() > 97.5) {
            throw new BadRequestException("OUTSIDE_INDIA", "Coordinates must be within India for a state or union territory destination");
        }
        d.setName(r.name().trim());
        d.setState(state);
        d.setDistrict(districtFor(state, r.district()));
        d.setNearestTown(blankToNull(r.nearestTown()));
        d.setCategory(r.category().trim());
        d.setDescription(r.description());
        d.setLatitude(r.latitude());
        d.setLongitude(r.longitude());
        d.setCoordinatesApproximate(r.coordinatesApproximate() == null || r.coordinatesApproximate());
        d.setMainImageUrl(blankToNull(r.mainImageUrl()));
        d.setImages(r.images() == null ? new ArrayList<>() : new ArrayList<>(r.images()));
        d.setImageCredit(blankToNull(r.imageCredit()));
        d.setWikipediaTitle(blankToNull(r.wikipediaTitle()));
        d.setBestSeason(blankToNull(r.bestSeason()));
        d.setRecommendedDurationDays(r.recommendedDurationDays());
        d.setEstimatedDailyBudget(r.estimatedDailyBudget());
        d.setBudgetIsEstimate(r.budgetIsEstimate() == null || r.budgetIsEstimate());
        d.setBudgetTier(r.estimatedDailyBudget().compareTo(BigDecimal.valueOf(2500)) <= 0 ? "BUDGET"
                : r.estimatedDailyBudget().compareTo(BigDecimal.valueOf(5000)) <= 0 ? "MID_RANGE" : "PREMIUM");
        d.setPopularity(r.popularity() == null ? 50 : r.popularity());
        d.setTags(r.tags() == null ? new ArrayList<>() : new ArrayList<>(r.tags()));
        d.setTravelTips(r.travelTips());
        d.setOpeningHours(blankToNull(r.openingHours()));
        d.setEntryFee(blankToNull(r.entryFee()));
        d.setOfficialWebsite(blankToNull(r.officialWebsite()));
        d.setSourceName(blankToNull(r.sourceName()));
        d.setSourceUrl(blankToNull(r.sourceUrl()));
        d.setFeatured(Boolean.TRUE.equals(r.featured()));
    }

    @Transactional
    public AttractionDto createAttraction(AttractionRequest r) {
        Destination d = find(r.destinationId());
        if (attractionRepository.findByDestinationIdAndNameIgnoreCase(d.getId(), r.name().trim()).isPresent()) {
            throw new ConflictException("DUPLICATE", "This destination already has an attraction with that name");
        }
        Attraction a = new Attraction();
        a.setDestination(d);
        a.setSortOrder((int) attractionRepository.countByDestinationId(d.getId()));
        applyAttraction(a, r);
        return DtoMapper.toAttractionDto(attractionRepository.save(a));
    }

    @Transactional
    public AttractionDto updateAttraction(Long id, AttractionRequest r) {
        Attraction a = attractionRepository.findById(id).orElseThrow(() -> NotFoundException.of("Attraction", id));
        applyAttraction(a, r);
        return DtoMapper.toAttractionDto(attractionRepository.save(a));
    }

    @Transactional
    public void deleteAttraction(Long id) {
        Attraction a = attractionRepository.findById(id).orElseThrow(() -> NotFoundException.of("Attraction", id));
        attractionRepository.delete(a);
    }

    private static void applyAttraction(Attraction a, AttractionRequest r) {
        a.setName(r.name().trim());
        a.setCategory(r.category());
        a.setDescription(r.description());
        a.setLatitude(r.latitude());
        a.setLongitude(r.longitude());
        a.setOpeningHours(blankToNull(r.openingHours()));
        a.setEntryFee(blankToNull(r.entryFee()));
        a.setOfficialWebsite(blankToNull(r.officialWebsite()));
        a.setSourceName(blankToNull(r.sourceName()));
    }
}
