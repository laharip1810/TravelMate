package com.travelmate.dto;

import com.travelmate.entity.enums.ExpenseCategory;
import com.travelmate.entity.enums.RateSource;
import com.travelmate.entity.enums.SplitType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ExpenseDtos {
    private ExpenseDtos() {
    }

    public record SplitShareRequest(@NotNull Long userId, @NotNull @DecimalMin("0") BigDecimal amount) {
    }

    public record ExpenseRequest(
            @NotBlank @Size(max = 160) String title,
            @NotNull ExpenseCategory category,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @NotBlank @Pattern(regexp = "^[A-Z]{3}$") String currency,
            @NotNull LocalDate expenseDate,
            Long paidByUserId,
            @Size(max = 500) String notes,
            SplitType splitType,
            List<Long> participantIds,
            @Valid List<SplitShareRequest> customShares) {
    }

    public record SplitDto(Long userId, String userName, BigDecimal shareAmount) {
    }

    public record ExpenseDto(Long id, Long tripId, String tripName, String title, ExpenseCategory category,
                             BigDecimal amount, String currency, BigDecimal amountInTripCurrency,
                             String tripCurrency, BigDecimal exchangeRate, RateSource rateSource,
                             LocalDateTime rateTimestamp, LocalDate expenseDate, String notes, SplitType splitType,
                             Long paidByUserId, String paidByName, Long bookingRecordId, List<SplitDto> splits,
                             LocalDateTime createdAt) {
    }

    public record CategoryBudgetDto(ExpenseCategory category, BigDecimal allocated, BigDecimal spent,
                                    BigDecimal remaining, BigDecimal utilizationPercent) {
    }

    public record DailySpendDto(LocalDate date, BigDecimal amount) {
    }

    public record BudgetSummaryDto(Long tripId, String currency, BigDecimal totalBudget, BigDecimal totalSpent,
                                   BigDecimal remaining, BigDecimal utilizationPercent,
                                   BigDecimal allocatedTotal, List<CategoryBudgetDto> categories,
                                   List<String> warnings, List<DailySpendDto> dailySpend, int expenseCount,
                                   String rateNote) {
    }

    public record AllocationEntry(@NotNull ExpenseCategory category, @NotNull @DecimalMin("0") BigDecimal amount) {
    }

    public record BudgetAllocationRequest(@DecimalMin("0") BigDecimal totalBudget,
                                          @NotNull @Valid List<AllocationEntry> allocations) {
    }

    public record BalanceDto(Long userId, String userName, BigDecimal paid, BigDecimal owed,
                             BigDecimal settlementsPaid, BigDecimal settlementsReceived, BigDecimal net) {
    }

    public record DebtDto(Long fromUserId, String fromUserName, Long toUserId, String toUserName,
                          BigDecimal amount) {
    }

    public record BalancesResponse(String currency, List<BalanceDto> balances, List<DebtDto> debts) {
    }

    public record SettlementRequest(@NotNull Long fromUserId, @NotNull Long toUserId,
                                    @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
                                    @Size(max = 300) String notes) {
    }

    public record SettlementDto(Long id, Long fromUserId, String fromUserName, Long toUserId, String toUserName,
                                BigDecimal amount, String currency, String notes, LocalDateTime settledAt) {
    }
}
