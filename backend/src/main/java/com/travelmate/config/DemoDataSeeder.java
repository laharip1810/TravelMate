package com.travelmate.config;

import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.*;
import com.travelmate.service.CurrencyService;
import com.travelmate.service.SplitCalculator;
import com.travelmate.util.ReferenceGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/**
 * Creates sample trips for the demo accounts (relative to today's date, so they never go stale).
 * Runs once: only when demo@travelmate.com exists and has no trips. Disable with DEMO_SEED_TRIPS=false.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {
    private final AppProperties props;
    private final UserRepository userRepository;
    private final TripRepository tripRepository;
    private final TripMemberRepository memberRepository;
    private final TripInvitationRepository invitationRepository;
    private final DestinationRepository destinationRepository;
    private final ActivityRepository activityRepository;
    private final ItineraryItemRepository itineraryRepository;
    private final ExpenseRepository expenseRepository;
    private final ExpenseSettlementRepository settlementRepository;
    private final TripBudgetAllocationRepository allocationRepository;
    private final NotificationRepository notificationRepository;
    private final BookingRecordRepository bookingRepository;
    private final CurrencyService currencyService;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!props.getDemo().isSeedSampleTrips()) {
            return;
        }
        Optional<User> demoOpt = userRepository.findByEmailIgnoreCase("demo@travelmate.com");
        if (demoOpt.isEmpty() || !tripRepository.findAccessibleByUser(demoOpt.get().getId(), true).isEmpty()) {
            return;
        }
        User demo = demoOpt.get();
        User priya = userRepository.findByEmailIgnoreCase("priya@travelmate.com").orElse(demo);
        User arjun = userRepository.findByEmailIgnoreCase("arjun@travelmate.com").orElse(demo);
        User sara = userRepository.findByEmailIgnoreCase("sara@travelmate.com").orElse(demo);
        LocalDate today = LocalDate.now();

        // 1. Upcoming group trip with shared expenses
        Trip goa = trip(demo, "Goa Beach Escape", dest("North Goa"), today.plusDays(14), today.plusDays(18), 4,
                "60000", "INR", TravelStyle.BALANCED, List.of("BEACHES", "FOOD", "CULTURAL"), TripStatus.UPCOMING);
        member(goa, priya, MemberRole.MEMBER);
        member(goa, arjun, MemberRole.MEMBER);
        member(goa, sara, MemberRole.MEMBER);
        itinerary(goa, demo, "North Goa", new int[]{1, 1, 2, 3, 4}, new String[]{"09:00", "15:00", "10:00", "08:30", "18:00"});
        List<Long> goaMembers = List.of(demo.getId(), priya.getId(), arjun.getId(), sara.getId());
        expense(goa, demo, "Beach villa deposit", ExpenseCategory.ACCOMMODATION, "8000", "INR", today.minusDays(3),
                SplitType.EQUAL, goaMembers, null);
        expense(goa, priya, "Seafood dinner at Baga", ExpenseCategory.FOOD, "3200", "INR", today.minusDays(2),
                SplitType.EQUAL, goaMembers, null);
        expense(goa, arjun, "Scooter rental (2 days)", ExpenseCategory.LOCAL_TRANSPORT, "2400", "INR", today.minusDays(1),
                SplitType.SELECTED, List.of(demo.getId(), arjun.getId()), null);
        expense(goa, sara, "Scuba diving booking", ExpenseCategory.ACTIVITIES, "7000", "INR", today.minusDays(1),
                SplitType.CUSTOM, null, Map.of(sara.getId(), new BigDecimal("3500"), demo.getId(), new BigDecimal("3500")));
        ExpenseSettlement s = new ExpenseSettlement();
        s.setTrip(goa);
        s.setFromUser(priya);
        s.setToUser(demo);
        s.setAmount(new BigDecimal("1000.00"));
        s.setCurrency("INR");
        s.setNotes("Partial settlement via UPI");
        s.setCreatedBy(priya);
        settlementRepository.save(s);
        allocate(goa, Map.of(ExpenseCategory.ACCOMMODATION, "22000", ExpenseCategory.FOOD, "12000",
                ExpenseCategory.ACTIVITIES, "12000", ExpenseCategory.LOCAL_TRANSPORT, "6000",
                ExpenseCategory.SHOPPING, "5000", ExpenseCategory.MISCELLANEOUS, "3000"));

        // 2. Ongoing trip (gives the dashboard a "today" itinerary)
        Trip hyd = trip(demo, "Hyderabad Food & Heritage", dest("Hyderabad"), today.minusDays(1), today.plusDays(1), 2,
                "18000", "INR", TravelStyle.BALANCED, List.of("FOOD", "HERITAGE"), TripStatus.ONGOING);
        itinerary(hyd, demo, "Hyderabad", new int[]{1, 2, 2, 3}, new String[]{"17:00", "09:00", "13:00", "10:00"});
        expense(hyd, demo, "Biryani lunch", ExpenseCategory.FOOD, "1400", "INR", today.minusDays(1), SplitType.NONE, null, null);
        expense(hyd, demo, "Auto rickshaw rides", ExpenseCategory.LOCAL_TRANSPORT, "650", "INR", today, SplitType.NONE, null, null);

        booking(goa, demo, BookingType.TRAIN, BookingStatus.CONFIRMED, "Mumbai CSMT to Madgaon (Konkan Railway)",
                "IRCTC", "https://www.irctc.co.in", "PNR 4521873690", "Mumbai", "Madgaon",
                goa.getStartDate().atTime(5, 10), goa.getStartDate().atTime(13, 45), 4, "4200");
        booking(goa, demo, BookingType.HOTEL, BookingStatus.PLANNED, "Beach villa near Calangute (shortlisted)",
                null, null, null, null, "Calangute", goa.getStartDate().atTime(14, 0), goa.getEndDate().atTime(11, 0), 4, null);
        booking(hyd, demo, BookingType.HOTEL, BookingStatus.CONFIRMED, "Hotel near Abids (booked on a travel site)",
                "Booking site", null, "HTL-88231", null, "Hyderabad", hyd.getStartDate().atTime(13, 0),
                hyd.getEndDate().atTime(11, 0), 2, "7600");

        // 3. Short international stopover in planning, in SGD, with an INR expense converted to SGD
        Trip sg = trip(demo, "Singapore Stopover", null, today.plusDays(60), today.plusDays(62), 2,
                "1500", "SGD", TravelStyle.BALANCED, List.of("FOOD", "SHOPPING"), TripStatus.PLANNING);
        sg.setDestinationName("Singapore");
        expense(sg, demo, "Airport transfer pre-booked", ExpenseCategory.TRANSPORT, "2600", "INR", today,
                SplitType.NONE, null, null);

        // 4. Completed trip (travel history)
        Trip jaipur = trip(demo, "Jaipur Heritage Weekend", dest("Jaipur"), today.minusDays(40), today.minusDays(38), 2,
                "25000", "INR", TravelStyle.BALANCED, List.of("HERITAGE", "SHOPPING"), TripStatus.COMPLETED);
        itinerary(jaipur, demo, "Jaipur", new int[]{1, 2, 3}, new String[]{"08:00", "10:00", "11:00"});
        itineraryRepository.findByTripIdOrdered(jaipur.getId()).forEach(i -> i.setCompleted(true));
        expense(jaipur, demo, "Heritage hotel (2 nights)", ExpenseCategory.ACCOMMODATION, "9800", "INR",
                today.minusDays(40), SplitType.NONE, null, null);
        expense(jaipur, demo, "Block-print textiles", ExpenseCategory.SHOPPING, "4200", "INR", today.minusDays(39),
                SplitType.NONE, null, null);

        // 5. A trip owned by Priya with a pending invitation for the demo user
        Trip kerala = trip(priya, "Kerala Backwaters & Tea Hills", dest("Munnar"), today.plusDays(30), today.plusDays(35), 3,
                "45000", "INR", TravelStyle.RELAXED, List.of("NATURE", "RELAXATION"), TripStatus.UPCOMING);
        TripInvitation inv = new TripInvitation();
        inv.setTrip(kerala);
        inv.setInvitedBy(priya);
        inv.setInvitedEmail(demo.getEmail());
        inv.setInvitedUser(demo);
        inv.setRole(MemberRole.MEMBER);
        inv.setToken(ReferenceGenerator.token());
        inv.setMessage("Join us for houseboats and tea estates!");
        invitationRepository.save(inv);

        note(demo, NotificationType.GENERAL, "Welcome to TravelMate", "Your sample trips are ready. Explore India by state, plan day by day and split expenses with friends.", "/app");
        note(demo, NotificationType.INVITATION, "Trip invitation", "Priya Sharma invited you to join \"Kerala Backwaters & Tea Hills\".", "/app/group");
        log.info("Demo sample trips created for demo@travelmate.com");
    }

    private Destination dest(String name) {
        return destinationRepository.findAll().stream().filter(d -> d.getName().equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    private Trip trip(User owner, String name, Destination d, LocalDate start, LocalDate end, int travellers, String budget,
                      String currency, TravelStyle style, List<String> interests, TripStatus status) {
        Trip t = new Trip();
        t.setOwner(owner);
        t.setName(name);
        t.setDestination(d);
        t.setDestinationName(d != null ? d.getName() : name);
        t.setStartDate(start);
        t.setEndDate(end);
        t.setTravellerCount(travellers);
        t.setTotalBudget(new BigDecimal(budget));
        t.setCurrency(currency);
        t.setTravelStyle(style);
        t.setInterests(new ArrayList<>(interests));
        t.setVisibility(TripVisibility.GROUP);
        t.setStatus(status);
        t.setNotes("Sample trip created for the demo account.");
        tripRepository.save(t);
        member(t, owner, MemberRole.OWNER);
        return t;
    }

    private void member(Trip t, User u, MemberRole role) {
        if (!memberRepository.existsByTripIdAndUserId(t.getId(), u.getId())) {
            memberRepository.save(new TripMember(t, u, role));
        }
    }

    private void itinerary(Trip t, User by, String destName, int[] days, String[] starts) {
        Destination d = dest(destName);
        if (d == null) {
            return;
        }
        List<Activity> acts = new ArrayList<>(activityRepository.findByDestinationIdOrderByNameAsc(d.getId()));
        acts.sort(Comparator.comparing((Activity a) -> a.getAttraction() != null)); // signature experiences first
        Map<Integer, Integer> order = new HashMap<>();
        for (int i = 0; i < days.length && i < acts.size(); i++) {
            Activity a = acts.get(i);
            ItineraryItem item = new ItineraryItem();
            item.setTrip(t);
            item.setDayNumber(days[i]);
            item.setItemDate(t.getStartDate().plusDays(days[i] - 1L));
            item.setSortOrder(order.merge(days[i], 1, Integer::sum) - 1);
            item.setTitle(a.getName());
            item.setDescription(a.getDescription());
            item.setActivity(a);
            item.setLocationName(a.getAttraction() != null ? a.getAttraction().getName() : d.getName());
            item.setLatitude(a.resolvedLatitude());
            item.setLongitude(a.resolvedLongitude());
            LocalTime st = LocalTime.parse(starts[i]);
            item.setStartTime(st);
            LocalTime et = st.plusMinutes(Math.round(a.getDurationHours().doubleValue() * 60));
            item.setEndTime(et.isBefore(st) ? LocalTime.of(23, 59) : et);
            item.setEstimatedCost(a.getEstimatedCost());
            item.setCurrency(a.getCurrency());
            item.setCreatedBy(by);
            itineraryRepository.save(item);
        }
    }

    private void expense(Trip t, User payer, String title, ExpenseCategory cat, String amount, String currency,
                         LocalDate date, SplitType type, List<Long> participants, Map<Long, BigDecimal> custom) {
        CurrencyService.RateQuote q = currencyService.quote(currency, t.getCurrency());
        BigDecimal amt = new BigDecimal(amount);
        BigDecimal converted = CurrencyService.convert(amt, q);
        Expense e = new Expense();
        e.setTrip(t);
        e.setPaidBy(payer);
        e.setCreatedBy(payer);
        e.setTitle(title);
        e.setCategory(cat);
        e.setAmount(amt.setScale(2));
        e.setCurrency(currency);
        e.setAmountInTripCurrency(converted);
        e.setExchangeRate(q.rate());
        e.setRateSource(q.source());
        e.setRateTimestamp(q.timestamp());
        e.setExpenseDate(date);
        e.setSplitType(type);
        List<Long> members = participants != null ? participants : new ArrayList<>(custom != null ? custom.keySet() : List.of());
        Map<Long, BigDecimal> shares = SplitCalculator.computeShares(type, converted, amt, members, participants,
                custom == null ? null : new LinkedHashMap<>(custom), q.rate());
        shares.forEach((uid, share) -> e.getSplits().add(new ExpenseSplit(e, userRepository.getReferenceById(uid), share)));
        expenseRepository.save(e);
    }

    private void booking(Trip t, User by, BookingType type, BookingStatus status, String title, String provider,
                         String url, String ref, String from, String to, java.time.LocalDateTime start,
                         java.time.LocalDateTime end, int travellers, String amount) {
        BookingRecord b = new BookingRecord();
        b.setUser(by);
        b.setTrip(t);
        b.setBookingType(type);
        b.setStatus(status);
        b.setTitle(title);
        b.setProviderName(provider);
        b.setProviderUrl(url);
        b.setReferenceNumber(ref);
        b.setFromLocation(from);
        b.setToLocation(to);
        b.setStartAt(start);
        b.setEndAt(end);
        b.setTravellerCount(travellers);
        b.setAmount(amount == null ? null : new BigDecimal(amount));
        b.setCurrency(t.getCurrency());
        b.setNotes("Sample record: booked outside TravelMate and noted here for planning.");
        bookingRepository.save(b);
    }

    private void allocate(Trip t, Map<ExpenseCategory, String> amounts) {
        amounts.forEach((c, a) -> {
            TripBudgetAllocation alloc = new TripBudgetAllocation();
            alloc.setTrip(t);
            alloc.setCategory(c);
            alloc.setAmount(new BigDecimal(a));
            allocationRepository.save(alloc);
        });
    }

    private void note(User u, NotificationType type, String title, String msg, String link) {
        Notification n = new Notification();
        n.setUser(u);
        n.setType(type);
        n.setTitle(title);
        n.setMessage(msg);
        n.setLink(link);
        notificationRepository.save(n);
    }
}
