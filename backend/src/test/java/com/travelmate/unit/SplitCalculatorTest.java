package com.travelmate.unit;

import com.travelmate.entity.enums.SplitType;
import com.travelmate.exception.BadRequestException;
import com.travelmate.service.SplitCalculator;
import com.travelmate.service.SplitCalculator.Balance;
import com.travelmate.service.SplitCalculator.Debt;
import com.travelmate.service.SplitCalculator.ExpenseEntry;
import com.travelmate.service.SplitCalculator.SettlementEntry;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SplitCalculatorTest {
    private static final List<Long> FOUR = List.of(1L, 2L, 3L, 4L);

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    @Test
    void equalSplitOfAccommodationBetweenFourTravellers() {
        Map<Long, BigDecimal> shares = SplitCalculator.computeShares(SplitType.EQUAL, bd("8000.00"), bd("8000"),
                FOUR, null, null, BigDecimal.ONE);
        assertThat(shares).hasSize(4);
        shares.values().forEach(v -> assertThat(v).isEqualByComparingTo("2000.00"));
    }

    @Test
    void selectedMemberSplitOnlyIncludesChosenMembers() {
        Map<Long, BigDecimal> shares = SplitCalculator.computeShares(SplitType.SELECTED, bd("2400.00"), bd("2400"),
                FOUR, List.of(1L, 3L), null, BigDecimal.ONE);
        assertThat(shares).containsOnlyKeys(1L, 3L);
        assertThat(shares.get(1L)).isEqualByComparingTo("1200.00");
    }

    @Test
    void selectedSplitRejectsNonMembers() {
        assertThatThrownBy(() -> SplitCalculator.computeShares(SplitType.SELECTED, bd("100"), bd("100"), FOUR,
                List.of(99L), null, BigDecimal.ONE)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void customSplitMustAddUp() {
        Map<Long, BigDecimal> custom = new LinkedHashMap<>();
        custom.put(1L, bd("5000"));
        custom.put(2L, bd("2000"));
        assertThatThrownBy(() -> SplitCalculator.computeShares(SplitType.CUSTOM, bd("8000"), bd("8000"), FOUR,
                null, custom, BigDecimal.ONE)).isInstanceOf(BadRequestException.class)
                .hasMessageContaining("add up");
    }

    @Test
    void customSplitInForeignCurrencyIsConvertedAndBalancedToTheCent() {
        Map<Long, BigDecimal> custom = new LinkedHashMap<>();
        custom.put(1L, bd("33.33"));
        custom.put(2L, bd("33.33"));
        custom.put(3L, bd("33.34"));
        BigDecimal rate = bd("83.50000000");
        BigDecimal total = bd("8350.00"); // 100 USD -> INR
        Map<Long, BigDecimal> shares = SplitCalculator.computeShares(SplitType.CUSTOM, total, bd("100"), FOUR,
                null, custom, rate);
        BigDecimal sum = shares.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sum).isEqualByComparingTo(total);
    }

    @Test
    void balancesWithMultiplePayersAndPartialSettlement() {
        // Trip with 4 members. A pays 8000 (equal split), B pays 4000 (equal split).
        Map<Long, BigDecimal> s1 = SplitCalculator.computeShares(SplitType.EQUAL, bd("8000"), bd("8000"), FOUR, null, null, BigDecimal.ONE);
        Map<Long, BigDecimal> s2 = SplitCalculator.computeShares(SplitType.EQUAL, bd("4000"), bd("4000"), FOUR, null, null, BigDecimal.ONE);
        List<ExpenseEntry> expenses = List.of(new ExpenseEntry(1L, s1), new ExpenseEntry(2L, s2));
        // C partially settles 1000 with A
        List<SettlementEntry> settlements = List.of(new SettlementEntry(3L, 1L, bd("1000")));

        Map<Long, Balance> b = SplitCalculator.balances(FOUR, expenses, settlements);
        // Each owes 3000 in total. A paid 8000 -> +5000, received 1000 -> +4000
        assertThat(b.get(1L).net()).isEqualByComparingTo("4000.00");
        // B paid 4000 -> +1000
        assertThat(b.get(2L).net()).isEqualByComparingTo("1000.00");
        // C owes 3000, paid 1000 settlement -> -2000
        assertThat(b.get(3L).net()).isEqualByComparingTo("-2000.00");
        // D owes 3000
        assertThat(b.get(4L).net()).isEqualByComparingTo("-3000.00");
        // Nets always add up to zero
        BigDecimal total = b.values().stream().map(Balance::net).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(total).isEqualByComparingTo("0");

        List<Debt> debts = SplitCalculator.simplifyDebts(b);
        BigDecimal owedToA = debts.stream().filter(d -> d.toUserId() == 1L).map(Debt::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal owedToB = debts.stream().filter(d -> d.toUserId() == 2L).map(Debt::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(owedToA).isEqualByComparingTo("4000.00");
        assertThat(owedToB).isEqualByComparingTo("1000.00");
        assertThat(debts).allMatch(d -> d.fromUserId() == 3L || d.fromUserId() == 4L);
    }

    @Test
    void unsplitPersonalExpensesDoNotAffectBalances() {
        Map<Long, Balance> b = SplitCalculator.balances(FOUR, List.of(new ExpenseEntry(1L, Map.of())), List.of());
        b.values().forEach(x -> assertThat(x.net()).isEqualByComparingTo("0"));
        assertThat(SplitCalculator.simplifyDebts(b)).isEmpty();
    }

    @Test
    void fullSettlementClearsDebts() {
        Map<Long, BigDecimal> s = SplitCalculator.computeShares(SplitType.EQUAL, bd("8000"), bd("8000"), FOUR, null, null, BigDecimal.ONE);
        List<SettlementEntry> settlements = List.of(new SettlementEntry(2L, 1L, bd("2000")),
                new SettlementEntry(3L, 1L, bd("2000")), new SettlementEntry(4L, 1L, bd("2000")));
        Map<Long, Balance> b = SplitCalculator.balances(FOUR, List.of(new ExpenseEntry(1L, s)), settlements);
        assertThat(SplitCalculator.simplifyDebts(b)).isEmpty();
    }
}
