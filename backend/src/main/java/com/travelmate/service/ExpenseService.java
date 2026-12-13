package com.travelmate.service;

import com.travelmate.dto.ExpenseDtos.*;
import com.travelmate.entity.BookingRecord;
import com.travelmate.entity.Expense;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.ExpenseCategory;
import com.travelmate.security.UserPrincipal;

import java.util.List;

public interface ExpenseService {
    List<ExpenseDto> list(Long tripId, UserPrincipal user);

    ExpenseDto create(Long tripId, ExpenseRequest request, UserPrincipal user);

    ExpenseDto update(Long expenseId, ExpenseRequest request, UserPrincipal user);

    void delete(Long expenseId, UserPrincipal user);

    BudgetSummaryDto budgetSummary(Long tripId, UserPrincipal user);

    BudgetSummaryDto setAllocations(Long tripId, BudgetAllocationRequest request, UserPrincipal user);

    BalancesResponse balances(Long tripId, UserPrincipal user);

    List<SettlementDto> settlements(Long tripId, UserPrincipal user);

    SettlementDto recordSettlement(Long tripId, SettlementRequest request, UserPrincipal user);

    void deleteSettlement(Long tripId, Long settlementId, UserPrincipal user);

    /** Creates the accommodation/transport expense for a confirmed booking linked to a trip (idempotent). */
    Expense recordBookingExpense(BookingRecord booking, ExpenseCategory category, User paidBy);

}
