package com.travelmate.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IndiaCatalogIntegrationTest extends AbstractIntegrationTest {

    @Test
    void everyStateAndUnionTerritoryHasMeaningfulCoverage() throws Exception {
        JsonNode states = read(mvc.perform(get("/api/states")).andExpect(status().isOk()).andReturn());
        assertThat(states.size()).isEqualTo(36);
        int ut = 0;
        for (JsonNode s : states) {
            assertThat(s.path("destinationCount").asLong()).as(s.path("name").asText()).isGreaterThanOrEqualTo(3);
            if ("UNION_TERRITORY".equals(s.path("regionType").asText())) {
                ut++;
            }
        }
        assertThat(ut).isEqualTo(8);
        mvc.perform(get("/api/states").param("type", "UNION_TERRITORY")).andExpect(jsonPath("$.length()").value(8));
    }

    @Test
    void telanganaPageHasDistrictsDestinationsAndARoute() throws Exception {
        mvc.perform(get("/api/states/telangana")).andExpect(status().isOk())
                .andExpect(jsonPath("$.state.name").value("Telangana"))
                .andExpect(jsonPath("$.destinations.length()").value(12))
                .andExpect(jsonPath("$.destinations[*].name", hasItems("Hyderabad", "Warangal", "Ramappa Temple",
                        "Laknavaram Lake", "Bogatha Waterfalls", "Ananthagiri Hills")))
                .andExpect(jsonPath("$.districts.length()").value(greaterThan(5)))
                .andExpect(jsonPath("$.suggestedRoute.length()").value(6))
                .andExpect(jsonPath("$.routeMapUrl").value(startsWith("https://www.google.com/maps/dir/?api=1&origin=")));
        mvc.perform(get("/api/states/TG")).andExpect(status().isOk());
        mvc.perform(get("/api/states/atlantis")).andExpect(status().isNotFound());
    }

    @Test
    void destinationDetailIsHonestAboutUnverifiedFacts() throws Exception {
        mvc.perform(get("/api/destinations/hampi")).andExpect(status().isOk())
                .andExpect(jsonPath("$.destination.stateName").value("Karnataka"))
                .andExpect(jsonPath("$.destination.coordinatesApproximate").value(true))
                .andExpect(jsonPath("$.destination.budgetIsEstimate").value(true))
                .andExpect(jsonPath("$.destination.mapLinks.directions").value(containsString("destination=Hampi")))
                .andExpect(jsonPath("$.attractions[*].name", hasItem("Virupaksha Temple")))
                .andExpect(jsonPath("$.attractions[0].mapLinks.openInMaps").value(startsWith("https://www.google.com/maps/search/")))
                .andExpect(jsonPath("$.openingHours").doesNotExist())
                .andExpect(jsonPath("$.entryFee").doesNotExist())
                .andExpect(jsonPath("$.sourceUrl").value(startsWith("https://en.wikipedia.org/wiki/")))
                .andExpect(jsonPath("$.dataNotice").value(containsString("estimates")))
                .andExpect(jsonPath("$.nearby.length()").value(greaterThan(0)));
    }

    @Test
    void searchFiltersByStateCategoryBudgetSeasonAndSorts() throws Exception {
        mvc.perform(get("/api/destinations").param("state", "kerala").param("size", "50"))
                .andExpect(jsonPath("$.totalElements").value(10))
                .andExpect(jsonPath("$.content[*].stateName", everyItem(is("Kerala"))));
        mvc.perform(get("/api/destinations").param("category", "Hill Station").param("size", "60"))
                .andExpect(jsonPath("$.content[*].category", everyItem(is("Hill Station"))));
        mvc.perform(get("/api/destinations").param("maxBudget", "2000").param("size", "60"))
                .andExpect(jsonPath("$.content[*].estimatedDailyBudget", everyItem(lessThanOrEqualTo(2000.0))));
        // Valley of Flowers (Jul–Sep) is in season in August but not in January
        mvc.perform(get("/api/destinations").param("q", "valley of flowers").param("month", "8"))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/destinations").param("q", "valley of flowers").param("month", "1"))
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/destinations").param("state", "goa").param("sort", "budget").param("direction", "asc"))
                .andExpect(jsonPath("$.content[0].estimatedDailyBudget").value(lessThanOrEqualTo(3500.0)));
        mvc.perform(get("/api/destinations").param("q", "warangal"))
                .andExpect(jsonPath("$.content[*].name", hasItem("Warangal")));
        mvc.perform(get("/api/destinations/recommendations").param("interests", "WILDLIFE").param("month", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reasons.length()").value(greaterThan(0)));
        mvc.perform(get("/api/destinations/collections")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].key", hasItems("hills", "coast", "heritage", "northeast")));
    }

    @Test
    void transportPlannerOnlyProvidesLinksNotLiveData() throws Exception {
        mvc.perform(get("/api/transport/plan").param("from", "Hyderabad").param("to", "Warangal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notice").value(containsString("does not check schedules")))
                .andExpect(jsonPath("$.links[*].url", hasItem(containsString("travelmode=driving"))))
                .andExpect(jsonPath("$.providers[*].name", hasItem("IRCTC")));
    }

    @Test
    void adminCanBulkImportCsvAndJsonWithRowErrors() throws Exception {
        String admin = login("admin@travelmate.com", "Admin@123");
        String csv = "name,state_code,district,category,latitude,longitude,best_season,estimated_daily_budget,tags,attractions\n"
                + "Kolleru Lake,AP,Eluru,Lake,16.65,81.20,Nov–Feb,1800,birds;lake,Kolleru Bird Sanctuary\n"
                + "Bad Row,XX,,Lake,16.6,81.2,,,,\n"
                + "Outside India,AP,,Lake,51.5,-0.12,,,,\n";
        MockMultipartFile file = new MockMultipartFile("file", "destinations.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        mvc.perform(auth(multipart("/api/admin/import/destinations").file(file).param("dryRun", "true"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(1))
                .andExpect(jsonPath("$.skipped").value(2));
        mvc.perform(get("/api/destinations").param("q", "kolleru")).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(auth(multipart("/api/admin/import/destinations").file(file), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(1))
                .andExpect(jsonPath("$.errors[0].row").value(3))
                .andExpect(jsonPath("$.errors[0].message").value(containsString("state_code")));
        mvc.perform(get("/api/destinations/kolleru-lake")).andExpect(status().isOk())
                .andExpect(jsonPath("$.destination.stateName").value("Andhra Pradesh"))
                .andExpect(jsonPath("$.attractions[0].name").value("Kolleru Bird Sanctuary"));
        // Re-importing updates instead of duplicating
        mvc.perform(auth(multipart("/api/admin/import/destinations").file(file), admin))
                .andExpect(jsonPath("$.created").value(0)).andExpect(jsonPath("$.updated").value(1));

        String json = "[{\"destination_slug\":\"kolleru-lake\",\"name\":\"Atapaka Bird Sanctuary\",\"category\":\"WILDLIFE\"}]";
        MockMultipartFile jf = new MockMultipartFile("file", "attractions.json", "application/json", json.getBytes(StandardCharsets.UTF_8));
        mvc.perform(auth(multipart("/api/admin/import/attractions").file(jf), admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.created").value(1));

        TestUser traveller = register("Not Admin Import");
        mvc.perform(auth(multipart("/api/admin/import/destinations").file(file), traveller)).andExpect(status().isForbidden());
        mvc.perform(auth(multipart("/api/admin/import/planets").file(file), admin)).andExpect(status().isBadRequest());
    }

    @Test
    void travellersCanAddAStayButOnlyEditTheirOwn() throws Exception {
        TestUser a = register("Stay Adder");
        TestUser b = register("Stay Other");
        long munnar = destinationId("munnar");
        var created = read(mvc.perform(jsonBody(auth(post("/api/hotels"), a), java.util.Map.of(
                        "destinationId", munnar, "name", "Hilltop Homestay (my find)", "propertyType", "HOMESTAY",
                        "priceTier", "BUDGET", "website", "https://example.com/stay")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userContributed").value(true))
                .andExpect(jsonPath("$.notice").value(containsString("does not take hotel reservations")))
                .andReturn());
        long id = created.path("id").asLong();
        mvc.perform(jsonBody(auth(put("/api/hotels/" + id), b), java.util.Map.of("destinationId", munnar,
                "name", "Hijack", "propertyType", "HOTEL", "priceTier", "LUXURY"))).andExpect(status().isForbidden());
        mvc.perform(auth(delete("/api/hotels/" + id), a)).andExpect(status().isNoContent());
    }

    @Test
    void adminCanEditStateDetailsButTravellersCannot() throws Exception {
        JsonNode tg = read(mvc.perform(get("/api/states/telangana")).andReturn()).path("state");
        long id = tg.path("id").asLong();
        java.util.Map<String, Object> body = new java.util.HashMap<>();
        body.put("capital", "Hyderabad");
        body.put("zone", "South");
        body.put("description", "Deccan state with Kakatiya temples and lakes.");
        body.put("officialTourismWebsite", "not-a-url");
        String admin = login("admin@travelmate.com", "Admin@123");
        mvc.perform(jsonBody(auth(put("/api/admin/states/" + id), admin), body)).andExpect(status().isBadRequest());
        body.put("officialTourismWebsite", "");
        mvc.perform(jsonBody(auth(put("/api/admin/states/" + id), admin), body)).andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Deccan state with Kakatiya temples and lakes."))
                .andExpect(jsonPath("$.destinationCount").value(12));
        TestUser traveller = register("State Editor");
        mvc.perform(jsonBody(auth(put("/api/admin/states/" + id), traveller), body)).andExpect(status().isForbidden());
    }
}
