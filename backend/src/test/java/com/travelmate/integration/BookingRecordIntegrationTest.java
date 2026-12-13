package com.travelmate.integration;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Booking records are manual notes about bookings made elsewhere - no reservations or payments. */
class BookingRecordIntegrationTest extends AbstractIntegrationTest {

    private Map<String, Object> train(long tripId, LocalDate day) {
        Map<String, Object> m = new HashMap<>();
        m.put("tripId", tripId);
        m.put("bookingType", "TRAIN");
        m.put("title", "Hyderabad to Madgaon");
        m.put("providerName", "IRCTC");
        m.put("providerUrl", "https://www.irctc.co.in");
        m.put("referenceNumber", "PNR 1234567890");
        m.put("fromLocation", "Secunderabad");
        m.put("toLocation", "Madgaon");
        m.put("startAt", day.atTime(6, 0).toString());
        m.put("endAt", day.atTime(20, 30).toString());
        m.put("travellerCount", 2);
        m.put("amount", "3400");
        m.put("currency", "INR");
        return m;
    }

    @Test
    void fullLifecycleWithItineraryExpenseAndNotifications() throws Exception {
        TestUser owner = register("Booking Owner");
        TestUser member = register("Booking Member");
        LocalDate start = LocalDate.now().plusDays(10);
        long trip = createTrip(owner, "Rail trip", start, start.plusDays(3), "40000", "INR");
        addMember(trip, owner, member, "MEMBER");

        long id = read(mvc.perform(jsonBody(auth(post("/api/bookings"), owner), train(trip, start)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PLANNED"))
                .andExpect(jsonPath("$.tripName").value("Rail trip"))
                .andReturn()).path("id").asLong();

        mvc.perform(jsonBody(auth(patch("/api/bookings/" + id + "/status"), owner), Map.of("status", "CONFIRMED")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
        mvc.perform(auth(get("/api/notifications"), member)).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.type == 'BOOKING_STATUS')]").exists());

        mvc.perform(auth(post("/api/bookings/" + id + "/itinerary"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.itineraryItemId").exists());
        mvc.perform(auth(get("/api/trips/" + trip + "/itinerary"), owner)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Hyderabad to Madgaon")));

        mvc.perform(auth(post("/api/bookings/" + id + "/expense"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.expenseId").exists());
        mvc.perform(auth(get("/api/trips/" + trip + "/budget-summary"), owner))
                .andExpect(jsonPath("$.totalSpent").value(3400.00));
        // Recording twice does not double count
        mvc.perform(auth(post("/api/bookings/" + id + "/expense"), owner)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/trips/" + trip + "/budget-summary"), owner))
                .andExpect(jsonPath("$.totalSpent").value(3400.00));

        mvc.perform(auth(get("/api/trips/" + trip + "/bookings"), member)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        // Members can view but only the recorder or the trip owner can change it
        mvc.perform(jsonBody(auth(patch("/api/bookings/" + id + "/status"), member), Map.of("status", "CANCELLED")))
                .andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/bookings"), owner)).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(auth(delete("/api/bookings/" + id), owner)).andExpect(status().isNoContent());
    }

    @Test
    void validationAndPrivacy() throws Exception {
        TestUser a = register("Booking Private");
        TestUser stranger = register("Booking Stranger");
        Map<String, Object> bad = new HashMap<>(Map.of("bookingType", "HOTEL", "title", "Stay",
                "startAt", "2027-01-05T14:00:00", "endAt", "2027-01-04T11:00:00"));
        mvc.perform(jsonBody(auth(post("/api/bookings"), a), bad)).andExpect(status().isBadRequest());
        mvc.perform(jsonBody(auth(post("/api/bookings"), a), Map.of("bookingType", "HOTEL", "title", "Stay",
                "providerUrl", "javascript:alert(1)"))).andExpect(status().isBadRequest());
        mvc.perform(jsonBody(auth(post("/api/bookings"), a), Map.of("bookingType", "CAB", "title", "x",
                "status", "PAID"))).andExpect(status().isBadRequest());
        long id = read(mvc.perform(jsonBody(auth(post("/api/bookings"), a), Map.of("bookingType", "HOTEL", "title", "Homestay in Coorg")))
                .andExpect(status().isCreated()).andReturn()).path("id").asLong();
        mvc.perform(auth(get("/api/bookings/" + id), stranger)).andExpect(status().isNotFound());
        mvc.perform(auth(post("/api/bookings/" + id + "/expense"), a)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/bookings")).andExpect(status().isUnauthorized());
        // Strangers cannot attach bookings to someone else's trip
        long trip = createTrip(a, "Private trip", LocalDate.now().plusDays(3), LocalDate.now().plusDays(5), "1000", "INR");
        mvc.perform(jsonBody(auth(post("/api/bookings"), stranger), train(trip, LocalDate.now().plusDays(3))))
                .andExpect(status().isNotFound());
    }
}
