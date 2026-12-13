package com.travelmate.unit;

import com.travelmate.util.MoneyUtils;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyUtilsTest {

    @Test
    void splitsEightThousandBetweenFourExactly() {
        List<BigDecimal> shares = MoneyUtils.splitEqually(new BigDecimal("8000"), 4);
        assertThat(shares).containsExactly(new BigDecimal("2000.00"), new BigDecimal("2000.00"),
                new BigDecimal("2000.00"), new BigDecimal("2000.00"));
    }

    @Test
    void distributesRoundingRemainderSoTotalIsPreserved() {
        List<BigDecimal> shares = MoneyUtils.splitEqually(new BigDecimal("100"), 3);
        assertThat(shares).containsExactly(new BigDecimal("33.34"), new BigDecimal("33.33"), new BigDecimal("33.33"));
        assertThat(shares.stream().reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo("100.00");
    }

    @Test
    void percentHandlesZeroWhole() {
        assertThat(MoneyUtils.percent(new BigDecimal("10"), BigDecimal.ZERO)).isEqualByComparingTo("0");
        assertThat(MoneyUtils.percent(new BigDecimal("40"), new BigDecimal("50"))).isEqualByComparingTo("80.0");
    }
}
