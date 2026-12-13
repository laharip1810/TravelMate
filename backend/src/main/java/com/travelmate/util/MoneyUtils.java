package com.travelmate.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** BigDecimal money helpers. Never use double for money. */
public final class MoneyUtils {
    private static final Set<String> ZERO_DECIMAL = Set.of("JPY", "KRW", "VND", "IDR_NONE");

    private MoneyUtils() {
    }

    public static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal scale(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    public static boolean isZeroDecimal(String currency) {
        return currency != null && ZERO_DECIMAL.contains(currency.toUpperCase());
    }


    /**
     * Splits {@code total} into {@code parts} equal shares rounded to cents. Any rounding remainder is distributed
     * one cent at a time to the first shares so that the shares always add up exactly to the total.
     */
    public static List<BigDecimal> splitEqually(BigDecimal total, int parts) {
        if (parts <= 0) {
            throw new IllegalArgumentException("parts must be positive");
        }
        BigDecimal scaledTotal = scale(total);
        long totalCents = scaledTotal.movePointRight(2).longValueExact();
        long base = Math.floorDiv(totalCents, parts);
        long remainder = totalCents - base * parts;
        List<BigDecimal> shares = new ArrayList<>(parts);
        for (int i = 0; i < parts; i++) {
            long cents = base + (i < remainder ? 1 : 0);
            shares.add(BigDecimal.valueOf(cents).movePointLeft(2).setScale(2, RoundingMode.UNNECESSARY));
        }
        return shares;
    }

    public static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.signum() == 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return part.multiply(BigDecimal.valueOf(100)).divide(whole, 1, RoundingMode.HALF_UP);
    }
}
