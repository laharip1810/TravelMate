package com.travelmate.integration.gemini;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.travelmate.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Optional;

/** Thin client for the Google Gemini generateContent REST API. The API key never leaves the backend. */
@Slf4j
@Component
public class GeminiClient {
    private final AppProperties props;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public record Turn(String role, String text) {
    }

    public GeminiClient(AppProperties props, RestClient.Builder builder, ObjectMapper objectMapper) {
        this.props = props;
        this.restClient = builder.build();
        this.objectMapper = objectMapper;
    }

    public boolean isConfigured() {
        return props.getGemini().isConfigured();
    }

    /** @return generated text, or empty if Gemini is not configured or the call failed. */
    public Optional<String> generate(String systemInstruction, List<Turn> history) {
        if (!isConfigured()) {
            return Optional.empty();
        }
        try {
            ObjectNode body = objectMapper.createObjectNode();
            body.putObject("systemInstruction").putArray("parts").addObject().put("text", systemInstruction);
            ArrayNode contents = body.putArray("contents");
            for (Turn t : history) {
                ObjectNode c = contents.addObject();
                c.put("role", "assistant".equalsIgnoreCase(t.role()) || "model".equalsIgnoreCase(t.role()) ? "model" : "user");
                c.putArray("parts").addObject().put("text", t.text());
            }
            ObjectNode gen = body.putObject("generationConfig");
            gen.put("temperature", 0.7);
            gen.put("maxOutputTokens", 2048);

            String url = props.getGemini().getBaseUrl().replaceAll("/+$", "") + "/models/"
                    + props.getGemini().getModel() + ":generateContent";
            String response = restClient.post().uri(url)
                    .header("x-goog-api-key", props.getGemini().getApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(objectMapper.writeValueAsString(body))
                    .retrieve().body(String.class);
            JsonNode root = objectMapper.readTree(response);
            JsonNode parts = root.path("candidates").path(0).path("content").path("parts");
            StringBuilder sb = new StringBuilder();
            for (JsonNode p : parts) {
                sb.append(p.path("text").asText(""));
            }
            String text = sb.toString().trim();
            if (text.isEmpty()) {
                log.warn("Gemini returned an empty response (finishReason={})",
                        root.path("candidates").path(0).path("finishReason").asText());
                return Optional.empty();
            }
            return Optional.of(text);
        } catch (Exception e) {
            log.warn("Gemini request failed: {}", e.getMessage());
            return Optional.empty();
        }
    }
}
