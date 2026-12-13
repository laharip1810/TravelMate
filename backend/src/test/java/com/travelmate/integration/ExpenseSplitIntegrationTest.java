package com.travelmate.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExpenseSplitIntegrationTest extends AbstractIntegrationTest {

    private Map<String, Object> expense(String title, String category, String amount, String currency, Long payer,
                                        String splitType) {
        Map<String, Object> m = new HashMap<>();
        m.put("title", title);
        m.put("category", category);
        m.put("amount", amount);
        m.put("currency", currency);
        m.put("expenseDate", LocalDate.now().toString());
        m.put("paidByUserId", payer);
        m.put("splitType", splitType);
        return m;
    }

    private BigDecimal netOf(JsonNode balances, long userId) {
        for (JsonNode b : balances.path("balances")) {
            if (b.path("userId").asLong() == userId) {
                return new BigDecimal(b.path("net").asText());
            }
        }
        throw new AssertionError("No balance for " + userId);
    }

    @Test
    void groupSplittingWithPartialSettlementsMultiplePayersAndCustomSplits() throws Exception {
        TestUser a = register("Anil");
        TestUser b = register("Bina");
        TestUser c = register("Chetan");
        TestUser d = register("Divya");
        long trip = createTrip(a, "Group Goa", LocalDate.now().plusDays(5), LocalDate.now().plusDays(8), "60000", "INR");
        addMember(trip, a, b, "MEMBER");
        addMember(trip, a, c, "MEMBER");
        addMember(trip, a, d, "MEMBER");

        // Four travellers share an accommodation expense of 8000 -> 2000 each
        var r = mvc.perform(jsonBody(auth(post("/api/trips/" + trip + "/expenses"), a),
                expense("Villa", "ACCOMMODATION", "8000", "INR", a.id(), "EQUAL")))
                .andExpect(status().isCreated()).andReturn();
        JsonNode exp = read(r);
        assertThat(exp.path("splits").size()).isEqualTo(4);
        for (JsonNode s : exp.path("splits")) {
            assertThat(new BigDecimal(s.path("shareAmount").asText())).isEqualByComparingTo("2000");
        }

        // Second payer: B pays 4000 split equally
        mvc.perform(jsonBody(auth(post("/api/trips/" + trip + "/expenses"), b),
                expense("Dinner", "FOOD", "4000", "INR", b.id(), "EQUAL"))).andExpect(status().isCreated());

        // Custom split: C pays 1000, 700 for C and 300 for D
        Map<String, Object> custom = expense("Taxi", "LOCAL_TRANSPORT", "1000", "INR", c.id(), "CUSTOM");
        custom.put("customShares", List.of(Map.of("userId", c.id(), "amount", "700"), Map.of("userId", d.id(), "amount", "300")));
        mvc.perform(jsonBody(auth(post("/api/trips/" + trip + "/expenses"), c), custom)).andExpect(status().isCreated());

        // Custom split that doesn't add up is rejected
        Map<String, Object> bad = expense("Bad", "FOOD", "1000", "INR", c.id(), "CUSTOM");
        bad.put("customShares", List.of(Map.of("userId", c.id(), "amount", "100")));
        mvc.perform(jsonBody(auth(post("/api/trips/" + trip + "/expenses"), c), bad))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("SPLIT_MISMATCH"));

        // Partial settlement: D pays A 1000
        mvc.perform(jsonBody(auth(post("/api/trips/" + trip + "/settlements"), d),
                Map.of("fromUserId", d.id(), "toUserId", a.id(), "amount", "1000", "notes", "UPI")))
                .andExpect(status().isCreated());

        JsonNode balances = read(mvc.perform(auth(get("/api/trips/" + trip + "/balances"), a))
                .andExpect(status().isOk()).andReturn());
        // A: paid 8000, owes 3000, received 1000 -> +4000
        assertThat(netOf(balances, a.id())).isEqualByComparingTo("4000");
        // B: paid 4000, owes 3000 -> +1000
        assertThat(netOf(balances, b.id())).isEqualByComparingTo("1000");
        // C: paid 1000, owes 3000 + 700 -> -2700
        assertThat(netOf(balances, c.id())).isEqualByComparingTo("-2700");
        // D: owes 3000 + 300, settled 1000 -> -2300
        assertThat(netOf(balances, d.id())).isEqualByComparingTo("-2300");
        BigDecimal totalDebts = BigDecimal.ZERO;
        for (JsonNode debt : balances.path("debts")) {
            totalDebts = totalDebts.add(new BigDecimal(debt.path("amount").asText()));
        }
        assertThat(totalDebts).isEqualByComparingTo("5000");

        mvc.perform(auth(get("/api/trips/" + trip + "/settlements"), b)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void foreignCurrencyExpensesAreConvertedAndBudgetIsTracked() throws Exception {
        TestUser u = register("Budget User");
        long trip = createTrip(u, "Budget trip", LocalDate.now().plusDays(5), LocalDate.now().plusDays(7), "10000", "INR");
        mvc.perform(jsonBody(auth(put("/api/trips/" + trip + "/budget-allocations"), u), Map.of("allocations", List.of(
                Map.of("category", "FOOD", "amount", "3000"), Map.of("category", "ACCOMMODATION", "amount", "6000")))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.allocatedTotal").value(9000.00));

        // 100 USD at the seeded demo rate of 88 -> 8800 INR, labelled as DEMO
        mvc.perform(jsonBody(auth(post("/api/trips/" + trip + "/expenses"), u),
                expense("Hotel prepaid", "ACCOMMODATION", "100", "USD", null, "NONE")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amountInTripCurrency").value(8800.00))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.rateSource").value("DEMO"));

        JsonNode summary = read(mvc.perform(auth(get("/api/trips/" + trip + "/budget-summary"), u))
                .andExpect(status().isOk()).andReturn());
        assertThat(new BigDecimal(summary.path("totalSpent").asText())).isEqualByComparingTo("8800");
        assertThat(new BigDecimal(summary.path("remaining").asText())).isEqualByComparingTo("1200");
        assertThat(new BigDecimal(summary.path("utilizationPercent").asText())).isEqualByComparingTo("88");
        assertThat(summary.path("warnings").toString()).contains("88");
        assertThat(summary.path("rateNote").asText()).contains("demo");

        // An 80% budget warning notification was created
        mvc.perform(auth(get("/api/notifications"), u)).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.type == 'BUDGET_WARNING')]").exists());

        // Editing and deleting expenses updates the totals
        long expenseId = read(mvc.perform(auth(get("/api/trips/" + trip + "/expenses"), u)).andReturn()).get(0).path("id").asLong();
        mvc.perform(jsonBody(auth(put("/api/expenses/" + expenseId), u),
                expense("Hotel prepaid", "ACCOMMODATION", "5000", "INR", null, "NONE"))).andExpect(status().isOk());
        mvc.perform(auth(get("/api/trips/" + trip + "/budget-summary"), u))
                .andExpect(jsonPath("$.totalSpent").value(5000.00));
        mvc.perform(auth(delete("/api/expenses/" + expenseId), u)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/trips/" + trip + "/budget-summary"), u))
                .andExpect(jsonPath("$.totalSpent").value(0.00));
    }

    @Test
    void currencyEndpointsLabelRateSource() throws Exception {
        mvc.perform(get("/api/currencies/convert").param("amount", "10").param("from", "EUR").param("to", "INR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("DEMO"))
                .andExpect(jsonPath("$.notice").exists());
    }
}
