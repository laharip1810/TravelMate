package com.travelmate.unit;

import com.travelmate.util.SeasonUtils;
import org.junit.jupiter.api.Test;

import java.time.Month;

import static org.assertj.core.api.Assertions.assertThat;

class SeasonUtilsTest {
    @Test
    void parsesWrappingRange() {
        assertThat(SeasonUtils.months("Oct–Mar")).containsExactlyInAnyOrder(Month.OCTOBER, Month.NOVEMBER,
                Month.DECEMBER, Month.JANUARY, Month.FEBRUARY, Month.MARCH);
        assertThat(SeasonUtils.inSeason("Oct–Mar", Month.JULY)).isFalse();
        assertThat(SeasonUtils.inSeason("Oct–Mar", Month.JANUARY)).isTrue();
    }

    @Test
    void parsesMultipleRangesAndSingles() {
        assertThat(SeasonUtils.months("May–Jun, Sep–Oct")).containsExactlyInAnyOrder(Month.MAY, Month.JUNE,
                Month.SEPTEMBER, Month.OCTOBER);
        assertThat(SeasonUtils.months("Feb")).containsExactly(Month.FEBRUARY);
        assertThat(SeasonUtils.months("Jul-Sep")).hasSize(3);
    }

    @Test
    void unknownTextMeansAnyTime() {
        assertThat(SeasonUtils.months("Year round")).isEmpty();
        assertThat(SeasonUtils.inSeason(null, Month.APRIL)).isTrue();
    }
}
