package com.travelmate.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TripItineraryIntegrationTest extends AbstractIntegrationTest {

    @Test
    void tripCrudLifecycle() throws Exception {
        TestUser u = register("Trip Crud");
        LocalDate start = LocalDate.now().plusDays(20);
        long id = createTrip(u, "Goa Getaway", start, start.plusDays(3), "40000", "INR");

        mvc.perform(auth(get("/api/trips/" + id), u)).andExpect(status().isOk())
                .andExpect(jsonPath("$.durationDays").value(4))
                .andExpect(jsonPath("$.destinationName").value("North Goa"))
                .andExpect(jsonPath("$.stateName").value("Goa"))
                .andExpect(jsonPath("$.myRole").value("OWNER"))
                .andExpect(jsonPath("$.status").value("PLANNING"));

        Map<String, Object> update = tripBody("Goa Getaway Updated", start, start.plusDays(4), 3, "45000", "INR");
        update.put("status", "UPCOMING");
        mvc.perform(jsonBody(auth(put("/api/trips/" + id), u), update)).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Goa Getaway Updated"))
                .andExpect(jsonPath("$.durationDays").value(5))
                .andExpect(jsonPath("$.status").value("UPCOMING"));

        mvc.perform(auth(get("/api/trips"), u)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));

        var dup = mvc.perform(auth(post("/api/trips/" + id + "/duplicate"), u)).andExpect(status().isCreated()).andReturn();
        long dupId = read(dup).path("id").asLong();
        assertThat(read(dup).path("name").asText()).endsWith("(Copy)");

        mvc.perform(auth(patch("/api/trips/" + id + "/archive"), u)).andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(true));
        mvc.perform(auth(get("/api/trips"), u)).andExpect(jsonPath("$.length()").value(1));

        mvc.perform(auth(delete("/api/trips/" + dupId), u)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/trips/" + dupId), u)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidTripDates() throws Exception {
        TestUser u = register("Bad Dates");
        mvc.perform(jsonBody(auth(post("/api/trips"), u), tripBody("Bad", LocalDate.now().plusDays(5),
                LocalDate.now().plusDays(2), 1, "1000", "INR"))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DATES"));
        mvc.perform(jsonBody(auth(post("/api/trips"), u), tripBody("Bad currency", LocalDate.now().plusDays(1),
                LocalDate.now().plusDays(2), 1, "1000", "XYZ"))).andExpect(status().isBadRequest());
    }

    @Test
    void itineraryBuilderWithConflictDetectionAndReordering() throws Exception {
        TestUser u = register("Itinerary User");
        LocalDate start = LocalDate.now().plusDays(30);
        long trip = createTrip(u, "Itinerary trip", start, start.plusDays(2), "30000", "INR");

        // Itinerary auto-generates one section per day
        mvc.perform(auth(get("/api/trips/" + trip + "/itinerary"), u)).andExpect(status().isOk())
                .andExpect(jsonPath("$.days.length()").value(3))
                .andExpect(jsonPath("$.days[1].date").value(start.plusDays(1).toString()));

        long a = addItem(u, trip, Map.of("dayNumber", 1, "title", "Beach morning", "startTime", "09:00", "endTime", "11:00"), false);
        // Adjacent: starts exactly when the previous ends -> no conflict
        long b = addItem(u, trip, Map.of("dayNumber", 1, "title", "Lunch", "startTime", "11:00", "endTime", "12:00"), false);
        // Overlapping -> created, but with a warning
        var res = mvc.perform(jsonBody(auth(post("/api/trips/" + trip + "/itinerary"), u),
                Map.of("dayNumber", 1, "title", "Kayaking", "startTime", "10:30", "endTime", "11:30")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.warning").exists())
                .andExpect(jsonPath("$.conflicts.length()").value(2)).andReturn();
        long c = read(res).path("item").path("id").asLong();

        // Add straight from an activity (auto-fills title, location and end time from duration)
        var fromActivity = mvc.perform(jsonBody(auth(post("/api/trips/" + trip + "/itinerary"), u),
                Map.of("dayNumber", 2, "activityId", firstActivityId("north-goa"), "startTime", "14:00"))).andExpect(status().isCreated()).andReturn();
        JsonNode act = read(fromActivity).path("item");
        assertThat(act.path("title").asText()).isNotBlank();
        assertThat(act.path("endTime").asText()).isEqualTo("16:00:00");
        assertThat(act.path("latitude").isNumber()).isTrue();

        // Out-of-range day and invalid times are rejected
        mvc.perform(jsonBody(auth(post("/api/trips/" + trip + "/itinerary"), u), Map.of("dayNumber", 4, "title", "Too late")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("DATE_OUT_OF_RANGE"));
        mvc.perform(jsonBody(auth(post("/api/trips/" + trip + "/itinerary"), u),
                Map.of("dayNumber", 1, "title", "Backwards", "startTime", "12:00", "endTime", "10:00")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TIME"));

        mvc.perform(auth(get("/api/trips/" + trip + "/itinerary"), u))
                .andExpect(jsonPath("$.conflictCount").value(2))
                .andExpect(jsonPath("$.days[0].hasConflicts").value(true));

        // Move the conflicting item to day 3 and reorder day 1
        mvc.perform(jsonBody(auth(put("/api/trips/" + trip + "/itinerary/reorder"), u), Map.of("items", List.of(
                Map.of("itemId", c, "dayNumber", 3, "sortOrder", 0),
                Map.of("itemId", b, "dayNumber", 1, "sortOrder", 0),
                Map.of("itemId", a, "dayNumber", 1, "sortOrder", 1)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conflictCount").value(0))
                .andExpect(jsonPath("$.days[0].items[0].id").value(b))
                .andExpect(jsonPath("$.days[2].items[0].id").value(c));

        mvc.perform(jsonBody(auth(patch("/api/itinerary/" + a + "/complete"), u), Map.of("completed", true)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.completed").value(true));
        mvc.perform(jsonBody(auth(put("/api/itinerary/" + a), u), Map.of("dayNumber", 2, "title", "Beach morning (moved)")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.item.dayNumber").value(2));
        mvc.perform(auth(delete("/api/itinerary/" + b), u)).andExpect(status().isNoContent());

        // Shortening the trip below a day that has items is blocked
        mvc.perform(jsonBody(auth(put("/api/trips/" + trip), u), tripBody("Itinerary trip", start, start.plusDays(1), 4, "30000", "INR")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ITINERARY_OUT_OF_RANGE"));
    }

    @Test
    void recommendationsExplainTheirReasons() throws Exception {
        TestUser u = register("Reco User");
        LocalDate start = LocalDate.now().plusDays(15);
        long trip = createTrip(u, "Reco trip", start, start.plusDays(2), "30000", "INR");
        mvc.perform(auth(get("/api/activities/recommendations").param("tripId", String.valueOf(trip)), u))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reasons").isArray())
                .andExpect(jsonPath("$[0].activity.destinationName").value("North Goa"));
        mvc.perform(get("/api/activities/recommendations").param("destinationId", String.valueOf(destinationId("hyderabad"))).param("availableHours", "2"))
                .andExpect(status().isOk());
    }

    private long addItem(TestUser u, long trip, Map<String, Object> body, boolean expectWarning) throws Exception {
        var r = mvc.perform(jsonBody(auth(post("/api/trips/" + trip + "/itinerary"), u), body))
                .andExpect(status().isCreated()).andReturn();
        JsonNode n = read(r);
        assertThat(n.path("warning").isMissingNode() || n.path("warning").isNull()).isEqualTo(!expectWarning);
        return n.path("item").path("id").asLong();
    }

    private long firstActivityId(String slug) throws Exception {
        return read(mvc.perform(get("/api/activities").param("destinationId", String.valueOf(destinationId(slug))))
                .andExpect(status().isOk()).andReturn()).path("content").get(0).path("id").asLong();
    }
}
