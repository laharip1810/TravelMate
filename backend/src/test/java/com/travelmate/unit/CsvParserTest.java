package com.travelmate.unit;

import com.travelmate.util.CsvParser;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvParserTest {
    @Test
    void handlesQuotesCommasAndNewlines() {
        String csv = "﻿name,description\r\nHampi,\"Ruins, boulders\"\nGokarna,\"Says \"\"hello\"\"\nline two\"\n";
        var rows = CsvParser.parseWithHeader(csv);
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).get("name")).isEqualTo("Hampi");
        assertThat(rows.get(0).get("description")).isEqualTo("Ruins, boulders");
        assertThat(rows.get(1).get("description")).isEqualTo("Says \"hello\"\nline two");
    }

    @Test
    void missingTrailingColumnsBecomeEmpty() {
        var rows = CsvParser.parseWithHeader("a,b,c\n1,2\n");
        assertThat(rows.get(0).get("c")).isEmpty();
    }

    @Test
    void rejectsUnterminatedQuote() {
        assertThatThrownBy(() -> CsvParser.parse("a\n\"open")).isInstanceOf(IllegalArgumentException.class);
    }
}
