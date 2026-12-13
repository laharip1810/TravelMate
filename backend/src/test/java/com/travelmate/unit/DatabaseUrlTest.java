package com.travelmate.unit;

import com.travelmate.config.DatabaseUrlEnvironmentPostProcessor;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseUrlTest {
    @Test
    void convertsRenderStyleUrl() {
        var p = DatabaseUrlEnvironmentPostProcessor.convert(
                "postgresql://travelmate:s3cr%40t@dpg-abc123-a.oregon-postgres.render.com/travelmate_db?sslmode=require");
        assertThat(p.get("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://dpg-abc123-a.oregon-postgres.render.com:5432/travelmate_db?sslmode=require");
        assertThat(p.get("spring.datasource.username")).isEqualTo("travelmate");
        assertThat(p.get("spring.datasource.password")).isEqualTo("s3cr@t");
    }

    @Test
    void keepsPortAndIgnoresOtherSchemes() {
        assertThat(DatabaseUrlEnvironmentPostProcessor.convert("postgres://u:p@host:6543/db").get("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://host:6543/db");
        assertThat(DatabaseUrlEnvironmentPostProcessor.convert("mysql://u:p@host/db")).isEmpty();
        assertThat(DatabaseUrlEnvironmentPostProcessor.convert("jdbc:postgresql://h/db").get("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://h/db");
    }
}
