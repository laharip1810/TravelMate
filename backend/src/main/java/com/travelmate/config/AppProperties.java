package com.travelmate.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/** Typed application settings bound from the "app.*" keys in application.yml / environment variables. */
@Data
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private String frontendUrl = "http://localhost:5173";
    private List<String> corsAllowedOrigins = new ArrayList<>();
    private String reportingCurrency = "INR";
    private Demo demo = new Demo();
    private Jwt jwt = new Jwt();
    private Gemini gemini = new Gemini();
    private Maps maps = new Maps();
    private Scheduling scheduling = new Scheduling();

    @Data
    public static class Demo {
        /** Creates sample trips for the demo accounts on first start (idempotent). */
        private boolean seedSampleTrips = true;
    }

    @Data
    public static class Jwt {
        private String secret;
        private long expirationMinutes = 1440;
        private String issuer = "travelmate";
    }

    @Data
    public static class Gemini {
        /** Backend-only secret. Never sent to the browser. */
        private String apiKey;
        private String model = "gemini-3.8-flash";
        private String baseUrl = "https://generativelanguage.googleapis.com/v1beta";
        private int timeoutSeconds = 30;
        private int rateLimitPerMinute = 10;

        public boolean isConfigured() {
            return apiKey != null && !apiKey.isBlank();
        }
    }

    @Data
    public static class Maps {
        private String tileUrl = "https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png";
        private String tileAttribution = "&copy; OpenStreetMap contributors";
    }

    @Data
    public static class Scheduling {
        private boolean enabled = true;
    }
}
