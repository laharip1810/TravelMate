package com.travelmate.service;

import com.travelmate.entity.enums.SplitType;
import com.travelmate.exception.BadRequestException;
import com.travelmate.util.MoneyUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Pure expense-splitting and balance logic (all amounts in the trip currency, BigDecimal, 2dp). */
public final class SplitCalculator {
    private SplitCalculator() {
    }

    /**
     * @param totalInTripCurrency expense total already converted to the trip currency
     * @param customShares        CUSTOM split amounts in the ORIGINAL expense currency (must add up to originalAmount)
     * @param rate                original-to-trip-currency exchange rate
     */
    public static Map<Long, BigDecimal> computeShares(SplitType type, BigDecimal totalInTripCurrency,
                                                      BigDecimal originalAmount, Collection<Long> memberIds,
                                                      Collection<Long> participantIds,
                                                      Map<Long, BigDecimal> customShares, BigDecimal rate) {
        Map<Long, BigDecimal> result = new LinkedHashMap<>();
        if (type == null || type == SplitType.NONE) {
            return result;
        }
        Set<Long> members = new LinkedHashSet<>(memberIds);
        switch (type) {
            case EQUAL -> assignEqual(result, new ArrayList<>(members), totalInTripCurrency);
            case SELECTED -> {
                if (participantIds == null || participantIds.isEmpty()) {
                    throw new BadRequestException("SPLIT_INVALID", "Select at least one member to split with");
                }
                List<Long> chosen = new ArrayList<>(new LinkedHashSet<>(participantIds));
                for (Long id : chosen) {
                    if (!members.contains(id)) {
                        throw new BadRequestException("SPLIT_INVALID", "User " + id + " is not a member of this trip");
                    }
                }
                assignEqual(result, chosen, totalInTripCurrency);
            }
            case CUSTOM -> {
                if (customShares == null || customShares.isEmpty()) {
                    throw new BadRequestException("SPLIT_INVALID", "Provide custom amounts for the split");
                }
                BigDecimal sum = BigDecimal.ZERO;
                for (var e : customShares.entrySet()) {
                    if (!members.contains(e.getKey())) {
                        throw new BadRequestException("SPLIT_INVALID", "User " + e.getKey() + " is not a member of this trip");
                    }
                    if (e.getValue().signum() < 0) {
                        throw new BadRequestException("SPLIT_INVALID", "Split amounts cannot be negative");
                    }
                    sum = sum.add(e.getValue());
                }
                if (sum.subtract(originalAmount).abs().compareTo(new BigDecimal("0.01")) > 0) {
                    throw new BadRequestException("SPLIT_MISMATCH", "Custom split amounts (" + MoneyUtils.scale(sum)
                            + ") must add up to the expense amount (" + MoneyUtils.scale(originalAmount) + ")");
                }
                BigDecimal allocated = BigDecimal.ZERO;
                Long largest = null;
                for (var e : customShares.entrySet()) {
                    BigDecimal converted = e.getValue().multiply(rate).setScale(2, RoundingMode.HALF_UP);
                    if (converted.signum() == 0) {
                        continue;
                    }
                    result.put(e.getKey(), converted);
                    allocated = allocated.add(converted);
                    if (largest == null || converted.compareTo(result.get(largest)) > 0) {
                        largest = e.getKey();
                    }
                }
                BigDecimal diff = MoneyUtils.scale(totalInTripCurrency).subtract(allocated);
                if (largest != null && diff.signum() != 0) {
                    result.put(largest, result.get(largest).add(diff));
                }
            }
            default -> {
            }
        }
        return result;
    }

    private static void assignEqual(Map<Long, BigDecimal> result, List<Long> ids, BigDecimal total) {
        if (ids.isEmpty()) {
            throw new BadRequestException("SPLIT_INVALID", "No members to split with");
        }
        List<BigDecimal> shares = MoneyUtils.splitEqually(total, ids.size());
        for (int i = 0; i < ids.size(); i++) {
            result.put(ids.get(i), shares.get(i));
        }
    }

    public record ExpenseEntry(Long payerId, Map<Long, BigDecimal> shares) {
    }

    public record SettlementEntry(Long fromUserId, Long toUserId, BigDecimal amount) {
    }

    public record Balance(Long userId, BigDecimal paid, BigDecimal owed, BigDecimal settlementsPaid,
                          BigDecimal settlementsReceived, BigDecimal net) {
    }

    public record Debt(Long fromUserId, Long toUserId, BigDecimal amount) {
    }

    /**
     * net = paid for shared expenses - own shares + settlements paid - settlements received.
     * Positive net means the member is owed money; negative means they owe.
     */
    public static Map<Long, Balance> balances(Collection<Long> memberIds, List<ExpenseEntry> expenses,
                                              List<SettlementEntry> settlements) {
        Map<Long, BigDecimal[]> acc = new LinkedHashMap<>();
        for (Long id : memberIds) {
            acc.put(id, new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
        }
        for (ExpenseEntry e : expenses) {
            if (e.shares() == null || e.shares().isEmpty()) {
                continue; // personal (unsplit) expenses do not affect group balances
            }
            BigDecimal total = e.shares().values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            acc.computeIfAbsent(e.payerId(), k -> zeros())[0] = acc.get(e.payerId())[0].add(total);
            e.shares().forEach((uid, share) -> acc.computeIfAbsent(uid, k -> zeros())[1] = acc.get(uid)[1].add(share));
        }
        for (SettlementEntry s : settlements) {
            acc.computeIfAbsent(s.fromUserId(), k -> zeros())[2] = acc.get(s.fromUserId())[2].add(s.amount());
            acc.computeIfAbsent(s.toUserId(), k -> zeros())[3] = acc.get(s.toUserId())[3].add(s.amount());
        }
        Map<Long, Balance> out = new LinkedHashMap<>();
        acc.forEach((id, v) -> {
            BigDecimal net = v[0].subtract(v[1]).add(v[2]).subtract(v[3]);
            out.put(id, new Balance(id, MoneyUtils.scale(v[0]), MoneyUtils.scale(v[1]), MoneyUtils.scale(v[2]),
                    MoneyUtils.scale(v[3]), MoneyUtils.scale(net)));
        });
        return out;
    }

    private static BigDecimal[] zeros() {
        return new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO};
    }

    /** Greedy simplification: largest debtor pays largest creditor until everyone is settled. */
    public static List<Debt> simplifyDebts(Map<Long, Balance> balances) {
        List<long[]> creditors = new ArrayList<>(); // [userId, cents]
        List<long[]> debtors = new ArrayList<>();
        balances.values().forEach(b -> {
            long cents = b.net().movePointRight(2).longValue();
            if (cents > 0) {
                creditors.add(new long[]{b.userId(), cents});
            } else if (cents < 0) {
                debtors.add(new long[]{b.userId(), -cents});
            }
        });
        Comparator<long[]> desc = (a, b) -> Long.compare(b[1], a[1]) != 0 ? Long.compare(b[1], a[1]) : Long.compare(a[0], b[0]);
        creditors.sort(desc);
        debtors.sort(desc);
        List<Debt> debts = new ArrayList<>();
        int i = 0;
        int j = 0;
        while (i < debtors.size() && j < creditors.size()) {
            long[] d = debtors.get(i);
            long[] c = creditors.get(j);
            long amt = Math.min(d[1], c[1]);
            if (amt > 0) {
                debts.add(new Debt(d[0], c[0], BigDecimal.valueOf(amt).movePointLeft(2).setScale(2, RoundingMode.UNNECESSARY)));
            }
            d[1] -= amt;
            c[1] -= amt;
            if (d[1] == 0) {
                i++;
            }
            if (c[1] == 0) {
                j++;
            }
        }
        return debts;
    }
}
