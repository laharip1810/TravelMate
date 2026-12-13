package com.travelmate.integration;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIntegrationTest extends AbstractIntegrationTest {

    @Test
    void registerLoginAndFetchProfile() throws Exception {
        TestUser u = register("Asha Rao");
        mvc.perform(auth(get("/api/users/me"), u)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(u.email()))
                .andExpect(jsonPath("$.roles[0]").value("TRAVELER"))
                .andExpect(jsonPath("$.preferences.preferredCurrency").value("INR"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        String token = login(u.email(), "Passw0rd!");
        mvc.perform(auth(get("/api/users/me"), token)).andExpect(status().isOk());
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        TestUser u = register("Dup User");
        mvc.perform(jsonBody(post("/api/auth/register"), Map.of("fullName", "Other", "email", u.email(),
                "password", "Passw0rd!"))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
    }

    @Test
    void weakPasswordFailsValidation() throws Exception {
        mvc.perform(jsonBody(post("/api/auth/register"), Map.of("fullName", "Weak", "email", "weak@example.com",
                "password", "short"))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void wrongPasswordReturns401() throws Exception {
        TestUser u = register("Wrong Pass");
        mvc.perform(jsonBody(post("/api/auth/login"), Map.of("email", u.email(), "password", "nope12345")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpointsRequireToken() throws Exception {
        mvc.perform(get("/api/trips")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer not-a-jwt")).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesToken() throws Exception {
        TestUser u = register("Logout User");
        mvc.perform(auth(post("/api/auth/logout"), u)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/users/me"), u)).andExpect(status().isUnauthorized());
    }

    @Test
    void profileCanBeUpdated() throws Exception {
        TestUser u = register("Profile User");
        mvc.perform(jsonBody(auth(put("/api/users/me"), u), Map.of("fullName", "Profile Updated",
                "preferredCurrency", "EUR", "travelStyle", "ADVENTURE", "interests", java.util.List.of("NATURE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Profile Updated"))
                .andExpect(jsonPath("$.preferences.preferredCurrency").value("EUR"));
    }

    @Test
    void publicCatalogueIsAccessibleWithoutLogin() throws Exception {
        mvc.perform(get("/api/destinations")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(253));
        mvc.perform(get("/api/destinations/featured")).andExpect(status().isOk());
        mvc.perform(get("/api/states")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(36));
        mvc.perform(get("/api/hotels")).andExpect(status().isOk());
        mvc.perform(get("/api/transport/providers")).andExpect(status().isOk());
        mvc.perform(get("/api/currencies")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(11));
        mvc.perform(get("/api/destinations").param("q", "hampi")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Hampi"));
        mvc.perform(get("/api/config/public")).andExpect(status().isOk())
                .andExpect(jsonPath("$.geminiConfigured").value(false))
                .andExpect(jsonPath("$.stateCount").value(36));
    }
}
