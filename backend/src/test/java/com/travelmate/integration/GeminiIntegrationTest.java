package com.travelmate.integration;

import com.travelmate.integration.gemini.GeminiClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.Map;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Gemini is mocked: the real API is never called from tests, and the key never reaches the browser. */
class GeminiIntegrationTest extends AbstractIntegrationTest {
    @MockBean
    GeminiClient gemini;

    @Test
    void geminiAnswerIsReturnedAndLabelled() throws Exception {
        when(gemini.isConfigured()).thenReturn(true);
        when(gemini.generate(anyString(), anyList())).thenReturn(Optional.of("### Day 1\n- Charminar (estimate: free entry varies)"));
        TestUser u = register("Gemini User");
        mvc.perform(jsonBody(auth(post("/api/assistant/chat"), u), Map.of("message", "Plan a day in Hyderabad")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiConfigured").value(true))
                .andExpect(jsonPath("$.reply.source").value("GEMINI"))
                .andExpect(jsonPath("$.reply.content").value(containsString("Charminar")))
                .andExpect(jsonPath("$.notice").value(containsString("Verify")));
        mvc.perform(get("/api/config/public")).andExpect(jsonPath("$.geminiConfigured").value(true))
                .andExpect(jsonPath("$.apiKey").doesNotExist());
    }

    @Test
    void geminiFailureFallsBackToOfflinePlanner() throws Exception {
        when(gemini.isConfigured()).thenReturn(true);
        when(gemini.generate(anyString(), anyList())).thenReturn(Optional.empty());
        TestUser u = register("Gemini Down");
        mvc.perform(jsonBody(auth(post("/api/assistant/chat"), u), Map.of("message", "Best time to visit Munnar?")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply.source").value("FALLBACK"))
                .andExpect(jsonPath("$.reply.content").value(containsString("Sep–Mar")))
                .andExpect(jsonPath("$.notice").value(containsString("temporarily unavailable")));
    }
}
