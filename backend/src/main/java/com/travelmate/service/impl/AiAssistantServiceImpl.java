package com.travelmate.service.impl;

import com.travelmate.config.AppProperties;
import com.travelmate.dto.AiDtos.*;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.AiSource;
import com.travelmate.entity.enums.MessageRole;
import com.travelmate.exception.NotFoundException;
import com.travelmate.exception.TooManyRequestsException;
import com.travelmate.integration.gemini.GeminiClient;
import com.travelmate.repository.*;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.AiAssistantService;
import com.travelmate.service.TripAccessService;
import com.travelmate.util.MoneyUtils;
import com.travelmate.util.RateLimiter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
public class AiAssistantServiceImpl implements AiAssistantService {
    static final String SYSTEM_PROMPT = """
            You are TravelMate AI, a warm, knowledgeable travel concierge inside TravelMate, an India-first
            travel planning app. You help travellers explore India's 28 states and 8 union territories (and
            international trips when asked): destination ideas, day-wise itineraries, best seasons, packing lists,
            budget estimates, cost-saving tips, local food and culture, family, pilgrimage and adventure travel.

            Strict rules:
            - You have NO access to live data. Never claim or invent live hotel or train availability, live prices,
              PNR or booking status, tickets, payments, flight status or weather. TravelMate does not make bookings:
              travellers book with providers (IRCTC, airlines, hotels, booking sites) and record the details in
              TravelMate's Bookings section.
            - Clearly label every cost as an "estimate" and state the assumptions (travellers, days, currency INR
              unless the trip uses another currency, what is included).
            - Do not state exact opening hours, entry fees or permit rules as fact. Say they change and advise
              checking the official website or local office.
            - Only recommend real, well-known places. If you are not sure a place exists, do not mention it.
            - Mention permits where commonly required (e.g. Inner Line Permits in parts of the Northeast, protected
              area permits in Ladakh or Lakshadweep) and altitude/acclimatisation for high places, without
              inventing specific rules.
            - Prefer concise, well-structured Markdown: short headings and bullet points.
            - For itineraries use "Day 1", "Day 2"... with morning / afternoon / evening suggestions and realistic
              travel times between places.
            - Respect the trip context provided (destination, dates, budget, travellers, interests, style).
            - Be culturally respectful and safety-conscious. Do not provide medical, legal or visa guarantees.
            """;

    private final AIConversationRepository conversationRepository;
    private final AIMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final ItineraryItemRepository itineraryRepository;
    private final ExpenseRepository expenseRepository;
    private final ActivityRepository activityRepository;
    private final DestinationRepository destinationRepository;
    private final StateRepository stateRepository;
    private final AttractionRepository attractionRepository;
    private final TripAccessService access;
    private final GeminiClient gemini;
    private final RateLimiter rateLimiter;

    public AiAssistantServiceImpl(AIConversationRepository conversationRepository, AIMessageRepository messageRepository,
                                  UserRepository userRepository, ItineraryItemRepository itineraryRepository,
                                  ExpenseRepository expenseRepository, ActivityRepository activityRepository,
                                  DestinationRepository destinationRepository, StateRepository stateRepository,
                                  AttractionRepository attractionRepository,
                                  TripAccessService access, GeminiClient gemini, AppProperties props) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.itineraryRepository = itineraryRepository;
        this.expenseRepository = expenseRepository;
        this.activityRepository = activityRepository;
        this.destinationRepository = destinationRepository;
        this.stateRepository = stateRepository;
        this.attractionRepository = attractionRepository;
        this.access = access;
        this.gemini = gemini;
        this.rateLimiter = new RateLimiter(Math.max(1, props.getGemini().getRateLimitPerMinute()), 60_000);
    }

    @Override
    @Transactional
    public ChatResponse chat(ChatRequest req, UserPrincipal user) {
        if (!rateLimiter.tryAcquire("ai:" + user.getId())) {
            throw new TooManyRequestsException("You're sending messages too quickly. Please wait a minute and try again.");
        }
        AIConversation conv;
        if (req.conversationId() != null) {
            conv = conversationRepository.findById(req.conversationId())
                    .filter(c -> c.getUser().getId().equals(user.getId()))
                    .orElseThrow(() -> NotFoundException.of("Conversation", req.conversationId()));
        } else {
            conv = new AIConversation();
            conv.setUser(userRepository.getReferenceById(user.getId()));
            String msg = req.message().trim();
            conv.setTitle(msg.length() > 60 ? msg.substring(0, 57) + "..." : msg);
        }
        Trip trip = null;
        Long tripId = req.tripId() != null ? req.tripId() : conv.getTrip() != null ? conv.getTrip().getId() : null;
        if (tripId != null) {
            trip = access.requireView(tripId, user); // only authorised trip context is shared with the AI
            conv.setTrip(trip);
        }
        conv.setUpdatedAt(LocalDateTime.now());
        conversationRepository.save(conv);

        AIMessage userMsg = save(conv, MessageRole.USER, req.message().trim(), null);

        List<AIMessage> history = messageRepository.findByConversationIdOrderByCreatedAtAscIdAsc(conv.getId());
        List<GeminiClient.Turn> turns = history.stream().skip(Math.max(0, history.size() - 20))
                .map(m -> new GeminiClient.Turn(m.getRole() == MessageRole.USER ? "user" : "model", m.getContent()))
                .toList();
        String context = trip == null ? "No specific trip selected." : tripContext(trip);
        Optional<String> answer = gemini.generate(SYSTEM_PROMPT + "\n\nTrip context:\n" + context, turns);

        AIMessage reply;
        String notice;
        if (answer.isPresent()) {
            reply = save(conv, MessageRole.ASSISTANT, answer.get(), AiSource.GEMINI);
            notice = "AI-generated suggestions and estimates from Gemini. Verify prices, timings and availability with official sources before you book.";
        } else {
            reply = save(conv, MessageRole.ASSISTANT, fallback(req.message(), trip), AiSource.FALLBACK);
            notice = gemini.isConfigured()
                    ? "Gemini is temporarily unavailable, so this answer comes from TravelMate's built-in offline planner."
                    : "Gemini is not configured (set GEMINI_API_KEY on the backend). This answer comes from TravelMate's built-in offline planner.";
        }
        return new ChatResponse(conv.getId(), toDto(userMsg), toDto(reply), gemini.isConfigured(), notice);
    }

    private AIMessage save(AIConversation conv, MessageRole role, String content, AiSource source) {
        AIMessage m = new AIMessage();
        m.setConversation(conv);
        m.setRole(role);
        m.setContent(content);
        m.setSource(source);
        return messageRepository.save(m);
    }

    String tripContext(Trip t) {
        StringBuilder sb = new StringBuilder();
        BigDecimal spent = expenseRepository.sumByTrip(t.getId());
        sb.append("- Trip: ").append(t.getName()).append('\n')
                .append("- Destination: ").append(t.getDestinationName())
                .append(t.getDestination() != null && t.getDestination().getStateName() != null
                        ? ", " + t.getDestination().getStateName() + ", India" : "").append('\n')
                .append("- Dates: ").append(t.getStartDate()).append(" to ").append(t.getEndDate())
                .append(" (").append(t.getDurationDays()).append(" days)\n")
                .append("- Travellers: ").append(t.getTravellerCount()).append('\n')
                .append("- Total budget: ").append(t.getTotalBudget()).append(' ').append(t.getCurrency()).append('\n')
                .append("- Spent so far: ").append(spent).append(' ').append(t.getCurrency())
                .append(", remaining: ").append(t.getTotalBudget().subtract(spent)).append(' ').append(t.getCurrency()).append('\n');
        if (t.getTravelStyle() != null) {
            sb.append("- Travel style: ").append(t.getTravelStyle()).append('\n');
        }
        if (!t.getInterests().isEmpty()) {
            sb.append("- Interests: ").append(String.join(", ", t.getInterests())).append('\n');
        }
        List<ItineraryItem> items = itineraryRepository.findByTripIdOrdered(t.getId());
        if (!items.isEmpty()) {
            sb.append("- Existing itinerary:\n");
            items.stream().limit(40).forEach(i -> sb.append("  Day ").append(i.getDayNumber()).append(": ")
                    .append(i.getStartTime() != null ? i.getStartTime() + "-" + i.getEndTime() + " " : "")
                    .append(i.getTitle()).append('\n'));
        }
        return sb.toString();
    }

    /** Finds a state or union territory named in the message, if any. */
    Optional<State> stateIn(String m) {
        return stateRepository.findAll().stream()
                .filter(st -> m.contains(st.getName().toLowerCase(Locale.ROOT)))
                .max(Comparator.comparingInt(st -> st.getName().length()));
    }

    /** Finds a catalogue destination named in the message, preferring the longest (most specific) name. */
    Optional<Destination> destinationIn(String m) {
        return destinationRepository.findAllWithState().stream()
                .filter(d -> {
                    String n = d.getName().toLowerCase(Locale.ROOT).replaceAll("\\s*\\(.*\\)", "");
                    return n.length() >= 4 && m.contains(n);
                })
                .max(Comparator.comparingInt(d -> d.getName().length()));
    }

    static int numberIn(String m, int fallback) {
        java.util.regex.Matcher dm = java.util.regex.Pattern.compile("(\\d{1,2})\\s*-?\\s*(day|night)").matcher(m);
        if (dm.find()) {
            return Math.max(1, Math.min(14, Integer.parseInt(dm.group(1))));
        }
        String[] words = {"one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten"};
        for (int i = 0; i < words.length; i++) {
            if (m.contains(words[i] + "-day") || m.contains(words[i] + " day") || m.contains(words[i] + " places")
                    || m.contains(words[i] + " destinations")) {
                return i + 1;
            }
        }
        return fallback;
    }

    /**
     * Deterministic, clearly-labelled offline answers so the assistant stays useful without Gemini.
     * Uses only TravelMate's own catalogue - no invented facts.
     */
    String fallback(String message, Trip trip) {
        String m = message.toLowerCase(Locale.ROOT);
        Destination tripDest = trip != null ? trip.getDestination() : null;
        Optional<Destination> named = destinationIn(m);
        Optional<State> state = stateIn(m);
        Destination dest = named.orElse(tripDest);
        String destName = dest != null ? dest.getName() : trip != null ? trip.getDestinationName() : "your destination";
        int days = numberIn(m, trip != null ? trip.getDurationDays() : 3);
        int travellers = trip != null ? trip.getTravellerCount() : 1;
        StringBuilder sb = new StringBuilder("**Offline planner** (Gemini is unavailable) - suggestions from TravelMate's own destination data, not live information.\n\n");

        if (m.contains("pack")) {
            sb.append("### Packing checklist for ").append(destName).append("\n")
                    .append("- ID (Aadhaar/passport), booking details saved offline, emergency contacts\n")
                    .append("- UPI app plus some cash and a card\n")
                    .append("- Clothing for ").append(days).append(" days: breathable layers, one warm layer, comfortable walking shoes\n")
                    .append("- Modest clothing and easy-to-remove footwear if you plan temple or gurdwara visits\n")
                    .append("- Sunscreen, sunglasses, personal medicines, ORS sachets and a small first-aid kit\n")
                    .append("- Phone, charger, power bank; reusable water bottle; rain jacket in the monsoon\n");
            if (dest != null && dest.getTags().contains("high altitude")) {
                sb.append("- Heavy woollens, gloves and a cap - this is a high-altitude area\n");
            }
            sb.append("\nCheck the weather forecast close to departure - TravelMate does not provide live weather.");
            return sb.toString();
        }
        if (m.contains("budget") || m.contains("cost") || m.contains("how much") || m.contains("expensive")) {
            if (dest != null) {
                BigDecimal perDay = dest.getEstimatedDailyBudget();
                BigDecimal total = perDay.multiply(BigDecimal.valueOf((long) days * travellers));
                sb.append("### Estimated budget for ").append(dest.getName()).append(" (estimate)\n")
                        .append("- TravelMate's estimated daily spend per person: ~").append(MoneyUtils.scale(perDay))
                        .append(' ').append(dest.getCurrency()).append("\n")
                        .append("- ").append(travellers).append(" traveller(s) x ").append(days).append(" day(s): ~")
                        .append(MoneyUtils.scale(total)).append(' ').append(dest.getCurrency()).append("\n");
                if (trip != null) {
                    sb.append("- Your trip budget: ").append(trip.getTotalBudget()).append(' ').append(trip.getCurrency()).append("\n");
                }
                sb.append("\nAssumptions: stays, local transport, food and sightseeing at a ")
                        .append(dest.getBudgetTier() == null ? "mid-range" : dest.getBudgetTier().replace('_', '-').toLowerCase(Locale.ROOT))
                        .append(" level; excludes long-distance travel. Actual costs vary by season.");
            } else {
                sb.append("Tell me the destination (for example \"budget for 4 days in Munnar\") or select a trip. ")
                        .append("A common split is ~35% stay, 20% transport, 20% food, 15% activities and 10% buffer.");
            }
            return sb.toString();
        }
        if (m.contains("best time") || m.contains("when to visit") || m.contains("season")) {
            if (dest != null) {
                sb.append("### When to visit ").append(dest.getName()).append("\n")
                        .append("- Usual best season: **").append(dest.getBestSeason() == null ? "varies" : dest.getBestSeason()).append("**\n")
                        .append("- Suggested stay: ").append(dest.getRecommendedDurationDays() == null ? "2-3" : dest.getRecommendedDurationDays()).append(" day(s)\n");
                if (dest.getTravelTips() != null) {
                    sb.append("\n").append(dest.getTravelTips());
                }
                return sb.toString();
            }
        }
        if (state.isPresent() && named.isEmpty() && !(m.contains("itinerary") || m.contains("plan"))) {
            State st = state.get();
            int n = numberIn(m, 6);
            List<Destination> list = destinationRepository.findByStateIdOrderByPopularityDesc(st.getId());
            sb.append("### ").append(Math.min(n, list.size())).append(" places to visit in ").append(st.getName()).append("\n");
            list.stream().limit(n).forEach(d -> sb.append("- **").append(d.getName()).append("** (").append(d.getCategory())
                    .append(", best ").append(d.getBestSeason() == null ? "season varies" : d.getBestSeason()).append(") - ")
                    .append(d.getDescription()).append("\n"));
            sb.append("\nOpen the ").append(st.getName()).append(" page in Discover for maps, attractions and a suggested route.");
            return sb.toString();
        }
        if (m.contains("save") || m.contains("cheap") || m.contains("saving")) {
            sb.append("### Cost-saving ideas\n")
                    .append("- Book trains early on IRCTC; check Tatkal rules if plans are last-minute\n")
                    .append("- Travel in the shoulder season and avoid long weekends and festival peaks\n")
                    .append("- Mix hotels with homestays, hostels or government tourism guest houses\n")
                    .append("- Use state buses, metros and shared autos instead of private taxis\n")
                    .append("- Eat at local messes and thalis; set a daily food budget\n")
                    .append("- Track every expense in TravelMate to catch overspending early");
            return sb.toString();
        }
        if (m.contains("itinerary") || m.contains("plan") || m.contains("day") || m.contains("schedule") || m.contains("trip")) {
            List<Destination> stops = new ArrayList<>();
            if (named.isEmpty() && state.isPresent()) {
                stops.addAll(destinationRepository.findByStateIdOrderByPopularityDesc(state.get().getId()).stream()
                        .limit(Math.max(1, Math.min(days, 4))).toList());
            } else if (dest != null) {
                stops.add(dest);
            }
            String where = state.isPresent() && named.isEmpty() ? state.get().getName() : destName;
            sb.append("### Suggested ").append(days).append("-day outline for ").append(where).append("\n");
            List<String> places = new ArrayList<>();
            for (Destination d : stops) {
                attractionRepository.findByDestinationIdOrderBySortOrderAsc(d.getId())
                        .forEach(a -> places.add(a.getName() + (stops.size() > 1 ? " (" + d.getName() + ")" : "")));
            }
            for (int d = 1; d <= Math.min(days, 7); d++) {
                sb.append("\n**Day ").append(d).append("**");
                if (stops.size() > 1) {
                    sb.append(" - ").append(stops.get(Math.min(stops.size() - 1, (d - 1) * stops.size() / Math.max(1, days))).getName());
                }
                sb.append("\n");
                if (!places.isEmpty()) {
                    sb.append("- Morning: ").append(places.get(((d - 1) * 2) % places.size())).append("\n");
                    if (places.size() > 1) {
                        sb.append("- Afternoon: ").append(places.get(((d - 1) * 2 + 1) % places.size())).append("\n");
                    }
                } else {
                    sb.append("- Morning: main landmark or a guided walk\n- Afternoon: museum, market or nature spot\n");
                }
                sb.append("- Evening: local food and a relaxed stroll\n");
            }
            sb.append("\nTravel times between places are not included - check them in Google Maps. ")
                    .append("Add places to your itinerary from the destination pages.");
            return sb.toString();
        }
        sb.append("I can help with places to visit in any Indian state, day-wise itineraries, best seasons, packing lists, ")
                .append("budget estimates and cost-saving tips. Try: \"Suggest five places to visit in Telangana\" or ")
                .append("\"Plan a four-day trip to Kerala\". For live prices and availability, check the provider's website.");
        return sb.toString();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConversationDto> conversations(UserPrincipal user) {
        return conversationRepository.findByUserIdOrderByUpdatedAtDesc(user.getId()).stream()
                .map(c -> new ConversationDto(c.getId(), c.getTitle(), c.getTrip() == null ? null : c.getTrip().getId(),
                        c.getTrip() == null ? null : c.getTrip().getName(), c.getCreatedAt(), c.getUpdatedAt(), null))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ConversationDto conversation(Long id, UserPrincipal user) {
        AIConversation c = conversationRepository.findById(id).filter(x -> x.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> NotFoundException.of("Conversation", id));
        List<AiMessageDto> msgs = messageRepository.findByConversationIdOrderByCreatedAtAscIdAsc(id).stream()
                .map(this::toDto).toList();
        return new ConversationDto(c.getId(), c.getTitle(), c.getTrip() == null ? null : c.getTrip().getId(),
                c.getTrip() == null ? null : c.getTrip().getName(), c.getCreatedAt(), c.getUpdatedAt(), msgs);
    }

    @Override
    @Transactional
    public void deleteConversation(Long id, UserPrincipal user) {
        AIConversation c = conversationRepository.findById(id).filter(x -> x.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> NotFoundException.of("Conversation", id));
        conversationRepository.delete(c);
    }

    @Override
    @Transactional(readOnly = true)
    public SuggestionsDto suggestions(Long tripId, UserPrincipal user) {
        List<String> q = new ArrayList<>();
        if (tripId != null) {
            Trip t = access.requireView(tripId, user);
            q.add("Create a day-wise itinerary for my " + t.getDurationDays() + "-day trip to " + t.getDestinationName());
            q.add("What should I pack for " + t.getDestinationName() + "?");
            q.add("Estimate my budget for " + t.getTravellerCount() + " traveller(s)");
            q.add("How can I save money on this trip?");
            q.add("Suggest family-friendly activities in " + t.getDestinationName());
            q.add("When is the best time to visit " + t.getDestinationName() + "?");
            q.add("Improve my current itinerary");
        } else {
            q.add("Suggest five places to visit in Telangana");
            q.add("Plan a four-day trip to Kerala");
            q.add("Create a budget-friendly itinerary for Goa");
            q.add("What is the best time to visit Ladakh?");
            q.add("Suggest temples to visit near Hyderabad");
            q.add("What should I pack for Manali?");
            q.add("Plan a family trip to Rajasthan");
            q.add("How can I save money on a trip to Darjeeling?");
        }
        return new SuggestionsDto(q, gemini.isConfigured(), gemini.isConfigured() ? null
                : "Gemini is not configured - the assistant will use its offline planner.");
    }

    private AiMessageDto toDto(AIMessage m) {
        return new AiMessageDto(m.getId(), m.getRole(), m.getContent(), m.getSource(), m.getCreatedAt());
    }
}
