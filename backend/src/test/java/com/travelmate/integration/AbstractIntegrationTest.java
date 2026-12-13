package com.travelmate.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {
    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper json;

    protected record TestUser(Long id, String email, String token) {
    }

    protected TestUser register(String name) throws Exception {
        String email = name.toLowerCase().replace(' ', '.') + "." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        Map<String, Object> body = Map.of("fullName", name, "email", email, "password", "Passw0rd!",
                "preferredCurrency", "INR", "travelStyle", "BALANCED", "interests", List.of("FOOD", "BEACHES"));
        MvcResult r = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isCreated()).andReturn();
        JsonNode n = json.readTree(r.getResponse().getContentAsString());
        return new TestUser(n.path("user").path("id").asLong(), email, n.path("token").asText());
    }

    protected String login(String email, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(r.getResponse().getContentAsString()).path("token").asText();
    }

    protected MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder b, TestUser u) {
        return b.header("Authorization", "Bearer " + u.token());
    }

    protected MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder b, String token) {
        return b.header("Authorization", "Bearer " + token);
    }

    protected MockHttpServletRequestBuilder jsonBody(MockHttpServletRequestBuilder b, Object body) throws Exception {
        return b.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }

    protected JsonNode read(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString());
    }

    private static Long northGoaId;

    /** Looks up a seeded destination id by slug (ids depend on insert order, so never hard-code them). */
    protected long destinationId(String slug) throws Exception {
        return read(mvc.perform(get("/api/destinations/" + slug)).andExpect(status().isOk()).andReturn())
                .path("destination").path("id").asLong();
    }

    protected Map<String, Object> tripBody(String name, LocalDate start, LocalDate end, int travellers, String budget,
                                           String currency) throws Exception {
        if (northGoaId == null) {
            northGoaId = destinationId("north-goa");
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("destinationId", northGoaId);
        m.put("startDate", start.toString());
        m.put("endDate", end.toString());
        m.put("travellerCount", travellers);
        m.put("totalBudget", budget);
        m.put("currency", currency);
        m.put("travelStyle", "BALANCED");
        m.put("interests", List.of("BEACHES"));
        return m;
    }

    protected long createTrip(TestUser owner, String name, LocalDate start, LocalDate end, String budget,
                              String currency) throws Exception {
        MvcResult r = mvc.perform(jsonBody(auth(post("/api/trips"), owner),
                tripBody(name, start, end, 4, budget, currency))).andExpect(status().isCreated()).andReturn();
        return read(r).path("id").asLong();
    }

    /** Invites the user to the trip and accepts the invitation. */
    protected void addMember(long tripId, TestUser owner, TestUser member, String role) throws Exception {
        MvcResult r = mvc.perform(jsonBody(auth(post("/api/trips/" + tripId + "/invitations"), owner),
                Map.of("email", member.email(), "role", role))).andExpect(status().isCreated()).andReturn();
        long invId = read(r).path("id").asLong();
        mvc.perform(auth(post("/api/invitations/" + invId + "/accept"), member)).andExpect(status().isOk());
    }
}
