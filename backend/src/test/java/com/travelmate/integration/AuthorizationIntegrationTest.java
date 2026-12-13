package com.travelmate.integration;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthorizationIntegrationTest extends AbstractIntegrationTest {

    @Test
    void travellersCannotUseAdminApis() throws Exception {
        TestUser u = register("Not Admin");
        mvc.perform(auth(get("/api/admin/dashboard"), u)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/admin/users"), u)).andExpect(status().isForbidden());
        mvc.perform(jsonBody(auth(post("/api/admin/destinations"), u), Map.of("name", "X"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/dashboard")).andExpect(status().isUnauthorized());
    }

    @Test
    void seededAdminCanUseAdminApis() throws Exception {
        String admin = login("admin@travelmate.com", "Admin@123");
        mvc.perform(auth(get("/api/admin/dashboard"), admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDestinations").value(253))
                .andExpect(jsonPath("$.totalStates").value(36));
        mvc.perform(auth(get("/api/admin/analytics"), admin)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/admin/users"), admin)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/admin/rates"), admin)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/admin/payments"), admin)).andExpect(status().isNotFound());
    }

    @Test
    void adminCanCreateAndDeleteADestination() throws Exception {
        String admin = login("admin@travelmate.com", "Admin@123");
        long karnataka = read(mvc.perform(get("/api/states/karnataka")).andReturn()).path("state").path("id").asLong();
        Map<String, Object> body = Map.ofEntries(Map.entry("name", "Aihole Test Site"), Map.entry("stateId", karnataka),
                Map.entry("district", "Bagalkot"), Map.entry("category", "Heritage"),
                Map.entry("latitude", 16.02), Map.entry("longitude", 75.88), Map.entry("estimatedDailyBudget", 2000),
                Map.entry("tags", List.of("chalukya")));
        var res = mvc.perform(jsonBody(auth(post("/api/admin/destinations"), admin), body))
                .andExpect(status().isCreated()).andReturn();
        long id = read(res).path("id").asLong();
        mvc.perform(get("/api/destinations/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.destination.name").value("Aihole Test Site"))
                .andExpect(jsonPath("$.destination.stateName").value("Karnataka"))
                .andExpect(jsonPath("$.destination.budgetIsEstimate").value(true));
        mvc.perform(auth(delete("/api/admin/destinations/" + id), admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/destinations/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void nonMembersCannotSeeOrModifyTrips() throws Exception {
        TestUser owner = register("Trip Owner");
        TestUser stranger = register("Stranger");
        long tripId = createTrip(owner, "Private trip", LocalDate.now().plusDays(10), LocalDate.now().plusDays(12), "20000", "INR");
        mvc.perform(auth(get("/api/trips/" + tripId), stranger)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/trips/" + tripId + "/expenses"), stranger)).andExpect(status().isNotFound());
        mvc.perform(auth(delete("/api/trips/" + tripId), stranger)).andExpect(status().isNotFound());
    }

    @Test
    void viewersCanReadButNotEdit() throws Exception {
        TestUser owner = register("Owner V");
        TestUser viewer = register("Viewer V");
        TestUser member = register("Member V");
        long tripId = createTrip(owner, "Shared trip", LocalDate.now().plusDays(10), LocalDate.now().plusDays(12), "20000", "INR");
        addMember(tripId, owner, viewer, "VIEWER");
        addMember(tripId, owner, member, "MEMBER");

        mvc.perform(auth(get("/api/trips/" + tripId), viewer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("VIEWER"));
        mvc.perform(jsonBody(auth(post("/api/trips/" + tripId + "/itinerary"), viewer),
                Map.of("dayNumber", 1, "title", "Should fail"))).andExpect(status().isForbidden());
        mvc.perform(jsonBody(auth(post("/api/trips/" + tripId + "/itinerary"), member),
                Map.of("dayNumber", 1, "title", "Member can add"))).andExpect(status().isCreated());
        // Only the owner can invite or delete
        mvc.perform(jsonBody(auth(post("/api/trips/" + tripId + "/invitations"), member),
                Map.of("email", "someone@example.com"))).andExpect(status().isForbidden());
        mvc.perform(auth(delete("/api/trips/" + tripId), member)).andExpect(status().isForbidden());
        // Viewers can still comment / suggest
        mvc.perform(jsonBody(auth(post("/api/trips/" + tripId + "/comments"), viewer),
                Map.of("content", "Let's try the spice farm!", "suggestion", true))).andExpect(status().isCreated());
    }
}
