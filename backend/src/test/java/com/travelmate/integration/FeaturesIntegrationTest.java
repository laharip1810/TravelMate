package com.travelmate.integration;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FeaturesIntegrationTest extends AbstractIntegrationTest {

    @Test
    void demoAccountHasSeededDashboardData() throws Exception {
        String token = login("demo@travelmate.com", "Demo@123");
        mvc.perform(auth(get("/api/dashboard"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.greetingName").value("Demo"))
                .andExpect(jsonPath("$.upcomingTrips.length()").value(greaterThan(0)))
                .andExpect(jsonPath("$.ongoingTrips.length()").value(1))
                .andExpect(jsonPath("$.upcomingItinerary.length()").value(greaterThan(0)))
                .andExpect(jsonPath("$.upcomingBookings.length()").value(greaterThan(0)))
                .andExpect(jsonPath("$.aiSuggestion").exists())
                .andExpect(jsonPath("$.pendingInvitations.length()").value(1))
                .andExpect(jsonPath("$.reportingCurrency").value("INR"));
        mvc.perform(auth(get("/api/users/me/history"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.completedTrips").value(1));
    }

    @Test
    void aiAssistantFallsBackGracefullyWithoutGemini() throws Exception {
        TestUser u = register("AI User");
        long trip = createTrip(u, "AI trip", LocalDate.now().plusDays(9), LocalDate.now().plusDays(11), "30000", "INR");
        var r = mvc.perform(jsonBody(auth(post("/api/assistant/chat"), u),
                Map.of("message", "Plan a 3 day itinerary", "tripId", trip)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiConfigured").value(false))
                .andExpect(jsonPath("$.reply.source").value("FALLBACK"))
                .andExpect(jsonPath("$.reply.content").value(containsString("Day 1")))
                .andExpect(jsonPath("$.notice").exists()).andReturn();
        long convId = read(r).path("conversationId").asLong();
        mvc.perform(jsonBody(auth(post("/api/assistant/chat"), u),
                Map.of("message", "What should I pack?", "conversationId", convId))).andExpect(status().isOk());
        mvc.perform(auth(get("/api/assistant/conversations/" + convId), u)).andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(4));
        mvc.perform(auth(get("/api/assistant/conversations"), u)).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(auth(get("/api/assistant/suggestions").param("tripId", String.valueOf(trip)), u))
                .andExpect(status().isOk()).andExpect(jsonPath("$.questions.length()").value(greaterThan(3)));
        // Other users cannot read the conversation
        TestUser other = register("AI Other");
        mvc.perform(auth(get("/api/assistant/conversations/" + convId), other)).andExpect(status().isNotFound());
        // Empty messages are rejected
        mvc.perform(jsonBody(auth(post("/api/assistant/chat"), u), Map.of("message", ""))).andExpect(status().isBadRequest());
    }

    @Test
    void reviewsFavouritesAndNotifications() throws Exception {
        TestUser u = register("Reviewer");
        long hotel = read(mvc.perform(get("/api/hotels").param("q", "Umaid Bhawan")).andReturn())
                .path("content").get(0).path("id").asLong();
        mvc.perform(jsonBody(auth(post("/api/reviews"), u), Map.of("targetType", "HOTEL", "targetId", hotel,
                "rating", 4, "title", "Lovely", "body", "Great stay"))).andExpect(status().isCreated());
        mvc.perform(jsonBody(auth(post("/api/reviews"), u), Map.of("targetType", "HOTEL", "targetId", hotel,
                "rating", 5))).andExpect(status().isConflict());
        mvc.perform(jsonBody(auth(post("/api/reviews"), u), Map.of("targetType", "HOTEL", "targetId", hotel,
                "rating", 7))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/reviews").param("targetType", "HOTEL").param("targetId", String.valueOf(hotel)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.count").value(1))
                .andExpect(jsonPath("$.averageRating").value(4.0));
        mvc.perform(get("/api/hotels/" + hotel)).andExpect(jsonPath("$.rating").value(4.0))
                .andExpect(jsonPath("$.priceBand.label").value(containsString("not a quote")));
        long reviewId = read(mvc.perform(auth(get("/api/reviews/mine"), u)).andReturn()).get(0).path("id").asLong();
        mvc.perform(jsonBody(auth(put("/api/reviews/" + reviewId), u), Map.of("rating", 2))).andExpect(status().isOk());

        String admin = login("admin@travelmate.com", "Admin@123");
        mvc.perform(jsonBody(auth(patch("/api/admin/reviews/" + reviewId), admin), Map.of("status", "HIDDEN")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/reviews").param("targetType", "HOTEL").param("targetId", String.valueOf(hotel)))
                .andExpect(jsonPath("$.count").value(0));

        long jaipur = destinationId("jaipur");
        mvc.perform(jsonBody(auth(post("/api/favourites"), u), Map.of("targetType", "DESTINATION", "targetId", jaipur)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Jaipur"));
        mvc.perform(auth(get("/api/favourites"), u)).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(auth(delete("/api/favourites/DESTINATION/" + jaipur), u)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/favourites"), u)).andExpect(jsonPath("$.length()").value(0));

        mvc.perform(auth(get("/api/notifications/unread-count"), u)).andExpect(status().isOk());
        mvc.perform(auth(post("/api/notifications/read-all"), u)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/notifications/unread-count"), u)).andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void mapsReportStraightLineDistanceAndGoogleMapsLinks() throws Exception {
        mvc.perform(get("/api/maps/distance").param("fromLat", "17.385").param("fromLng", "78.4867")
                        .param("toLat", "17.9689").param("toLng", "79.5941"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.note").value(containsString("not a road distance")));
        mvc.perform(get("/api/maps/route")).andExpect(status().isNotFound());
        long hyd = destinationId("hyderabad");
        mvc.perform(get("/api/maps/points").param("destinationId", String.valueOf(hyd))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].directionsUrl").value(containsString("https://www.google.com/maps/dir/?api=1&destination=")));
        mvc.perform(get("/api/maps/points").param("state", "telangana")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(12));
        mvc.perform(get("/api/destinations/" + hyd + "/nearby")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].distanceKm").exists());
    }

    @Test
    void offlinePlannerAnswersIndiaQuestionsFromTheCatalogue() throws Exception {
        TestUser u = register("India AI");
        mvc.perform(jsonBody(auth(post("/api/assistant/chat"), u), Map.of("message", "Suggest five places to visit in Telangana")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply.source").value("FALLBACK"))
                .andExpect(jsonPath("$.reply.content").value(containsString("places to visit in Telangana")))
                .andExpect(jsonPath("$.reply.content").value(containsString("Hyderabad")));
        mvc.perform(jsonBody(auth(post("/api/assistant/chat"), u), Map.of("message", "Plan a four-day trip to Kerala")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply.content").value(containsString("Day 4")))
                .andExpect(jsonPath("$.reply.content").value(containsString("Kerala")));
    }
}
