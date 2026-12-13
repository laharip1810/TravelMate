package com.travelmate.controller;

import com.travelmate.dto.ExpenseDtos.*;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.ExpenseService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Expenses, budget & settlements")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ExpenseController {
    private final ExpenseService service;

    @GetMapping("/trips/{tripId}/expenses")
    public List<ExpenseDto> list(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId) {
        return service.list(tripId, user);
    }

    @PostMapping("/trips/{tripId}/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseDto create(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId,
                             @Valid @RequestBody ExpenseRequest req) {
        return service.create(tripId, req, user);
    }

    @PutMapping("/expenses/{id}")
    public ExpenseDto update(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                             @Valid @RequestBody ExpenseRequest req) {
        return service.update(id, req, user);
    }

    @DeleteMapping("/expenses/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        service.delete(id, user);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/trips/{tripId}/budget-summary")
    public BudgetSummaryDto budget(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId) {
        return service.budgetSummary(tripId, user);
    }

    @PutMapping("/trips/{tripId}/budget-allocations")
    public BudgetSummaryDto allocations(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId,
                                        @Valid @RequestBody BudgetAllocationRequest req) {
        return service.setAllocations(tripId, req, user);
    }

    @GetMapping("/trips/{tripId}/balances")
    public BalancesResponse balances(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId) {
        return service.balances(tripId, user);
    }

    @GetMapping("/trips/{tripId}/settlements")
    public List<SettlementDto> settlements(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId) {
        return service.settlements(tripId, user);
    }

    @PostMapping("/trips/{tripId}/settlements")
    @ResponseStatus(HttpStatus.CREATED)
    public SettlementDto settle(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId,
                                @Valid @RequestBody SettlementRequest req) {
        return service.recordSettlement(tripId, req, user);
    }

    @DeleteMapping("/trips/{tripId}/settlements/{settlementId}")
    public ResponseEntity<Void> deleteSettlement(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId,
                                                 @PathVariable Long settlementId) {
        service.deleteSettlement(tripId, settlementId, user);
        return ResponseEntity.noContent().build();
    }
}
