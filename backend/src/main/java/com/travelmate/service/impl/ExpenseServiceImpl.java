package com.travelmate.service.impl;

import com.travelmate.dto.ExpenseDtos.*;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.exception.BadRequestException;
import com.travelmate.exception.ForbiddenException;
import com.travelmate.exception.NotFoundException;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.*;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.*;
import com.travelmate.util.MoneyUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExpenseServiceImpl implements ExpenseService {
    private final ExpenseRepository expenseRepository;
    private final ExpenseSettlementRepository settlementRepository;
    private final TripBudgetAllocationRepository allocationRepository;
    private final TripMemberRepository memberRepository;
    private final TripRepository tripRepository;
    private final UserRepository userRepository;
    private final TripAccessService access;
    private final CurrencyService currencyService;
    private final NotificationService notificationService;

    @Override
    @Transactional(readOnly = true)
    public List<ExpenseDto> list(Long tripId, UserPrincipal user) {
        access.requireView(tripId, user);
        return expenseRepository.findByTripIdWithSplits(tripId).stream().map(DtoMapper::toExpenseDto).toList();
    }

    @Override
    @Transactional
    public ExpenseDto create(Long tripId, ExpenseRequest req, UserPrincipal user) {
        Trip trip = access.requireEdit(tripId, user);
        Expense e = new Expense();
        e.setTrip(trip);
        e.setCreatedBy(userRepository.getReferenceById(user.getId()));
        apply(trip, e, req, user);
        expenseRepository.save(e);
        afterChange(trip, e, user, "added");
        return DtoMapper.toExpenseDto(e);
    }

    @Override
    @Transactional
    public ExpenseDto update(Long expenseId, ExpenseRequest req, UserPrincipal user) {
        Expense e = findExpense(expenseId);
        Trip trip = access.requireEdit(e.getTrip().getId(), user);
        requireExpenseEditor(e, trip, user);
        apply(trip, e, req, user);
        expenseRepository.flush();
        afterChange(trip, e, user, "updated");
        return DtoMapper.toExpenseDto(e);
    }

    @Override
    @Transactional
    public void delete(Long expenseId, UserPrincipal user) {
        Expense e = findExpense(expenseId);
        Trip trip = access.requireEdit(e.getTrip().getId(), user);
        requireExpenseEditor(e, trip, user);
        expenseRepository.delete(e);
        expenseRepository.flush();
        updateBudgetWarningLevel(trip);
    }

    private void requireExpenseEditor(Expense e, Trip trip, UserPrincipal user) {
        boolean owner = access.roleOf(trip.getId(), user.getId()).map(r -> r == MemberRole.OWNER).orElse(false);
        if (!owner && !e.getCreatedBy().getId().equals(user.getId()) && !e.getPaidBy().getId().equals(user.getId())) {
            throw new ForbiddenException("Only the trip owner, the payer or the creator can change this expense");
        }
    }

    private void apply(Trip trip, Expense e, ExpenseRequest req, UserPrincipal user) {
        currencyService.validateSupported(req.currency());
        if (req.expenseDate().isAfter(LocalDate.now().plusYears(2))) {
            throw new BadRequestException("Expense date is too far in the future");
        }
        List<Long> memberIds = memberRepository.findByTripIdWithUser(trip.getId()).stream()
                .filter(m -> m.getRole() != MemberRole.VIEWER)
                .map(m -> m.getUser().getId()).toList();
        Long payerId = req.paidByUserId() == null ? user.getId() : req.paidByUserId();
        if (!access.isMember(trip.getId(), payerId)) {
            throw new BadRequestException("SPLIT_INVALID", "The payer must be a member of this trip");
        }
        CurrencyService.RateQuote quote = currencyService.quote(req.currency(), trip.getCurrency());
        BigDecimal converted = CurrencyService.convert(req.amount(), quote);

        e.setTitle(req.title().trim());
        e.setCategory(req.category());
        e.setAmount(MoneyUtils.scale(req.amount()));
        e.setCurrency(req.currency());
        e.setAmountInTripCurrency(converted);
        e.setExchangeRate(quote.rate());
        e.setRateSource(quote.source());
        e.setRateTimestamp(quote.timestamp());
        e.setExpenseDate(req.expenseDate());
        e.setNotes(req.notes());
        e.setPaidBy(userRepository.getReferenceById(payerId));
        SplitType type = req.splitType() == null ? SplitType.NONE : req.splitType();
        e.setSplitType(type);

        Map<Long, BigDecimal> custom = null;
        if (req.customShares() != null) {
            custom = new LinkedHashMap<>();
            for (SplitShareRequest s : req.customShares()) {
                custom.merge(s.userId(), s.amount(), BigDecimal::add);
            }
        }
        Map<Long, BigDecimal> shares = SplitCalculator.computeShares(type, converted, req.amount(), memberIds,
                req.participantIds(), custom, quote.rate());
        e.getSplits().clear();
        expenseRepository.flush(); // ensure orphaned splits are removed before re-inserting (unique constraint)
        shares.forEach((uid, amt) -> e.getSplits().add(new ExpenseSplit(e, userRepository.getReferenceById(uid), amt)));
    }

    private void afterChange(Trip trip, Expense e, UserPrincipal actor, String verb) {
        updateBudgetWarningLevel(trip);
        if (!e.getSplits().isEmpty()) {
            for (ExpenseSplit s : e.getSplits()) {
                if (!s.getUser().getId().equals(actor.getId())) {
                    notificationService.notifyUserId(s.getUser().getId(), NotificationType.EXPENSE_UPDATE,
                            "Shared expense " + verb, actor.getFullName() + " " + verb + " \"" + e.getTitle()
                                    + "\". Your share: " + s.getShareAmount() + " " + trip.getCurrency() + ".",
                            "/app/trips/" + trip.getId() + "/split", "EXPENSE", e.getId());
                }
            }
        }
    }

    /** Sends one warning per threshold (80% and 100%) to all editors of the trip. */
    private void updateBudgetWarningLevel(Trip trip) {
        if (trip.getTotalBudget().signum() <= 0) {
            return;
        }
        BigDecimal spent = expenseRepository.sumByTrip(trip.getId());
        BigDecimal pct = MoneyUtils.percent(spent, trip.getTotalBudget());
        int level = pct.compareTo(BigDecimal.valueOf(100)) >= 0 ? 100 : pct.compareTo(BigDecimal.valueOf(80)) >= 0 ? 80 : 0;
        if (level > trip.getBudgetWarningLevel()) {
            String msg = level == 100
                    ? "You have exceeded the budget for \"" + trip.getName() + "\" (" + pct + "% used)."
                    : "You have used " + pct + "% of the budget for \"" + trip.getName() + "\".";
            for (TripMember m : memberRepository.findByTripIdWithUser(trip.getId())) {
                notificationService.notify(m.getUser(), NotificationType.BUDGET_WARNING, "Budget warning", msg,
                        "/app/trips/" + trip.getId() + "/budget", "TRIP", trip.getId());
            }
        }
        trip.setBudgetWarningLevel(level);
    }

    @Override
    @Transactional(readOnly = true)
    public BudgetSummaryDto budgetSummary(Long tripId, UserPrincipal user) {
        Trip trip = access.requireView(tripId, user);
        return summarize(trip);
    }

    private BudgetSummaryDto summarize(Trip trip) {
        List<Expense> expenses = expenseRepository.findByTripIdWithSplits(trip.getId());
        Map<ExpenseCategory, BigDecimal> allocated = new EnumMap<>(ExpenseCategory.class);
        allocationRepository.findByTripId(trip.getId()).forEach(a -> allocated.put(a.getCategory(), a.getAmount()));
        Map<ExpenseCategory, BigDecimal> spent = new EnumMap<>(ExpenseCategory.class);
        Map<LocalDate, BigDecimal> daily = new TreeMap<>();
        BigDecimal total = BigDecimal.ZERO;
        boolean fallbackUsed = false;
        boolean staleUsed = false;
        for (Expense e : expenses) {
            spent.merge(e.getCategory(), e.getAmountInTripCurrency(), BigDecimal::add);
            daily.merge(e.getExpenseDate(), e.getAmountInTripCurrency(), BigDecimal::add);
            total = total.add(e.getAmountInTripCurrency());
            fallbackUsed |= e.getRateSource() == RateSource.DEMO;
            staleUsed |= e.getRateSource() == RateSource.MANUAL;
        }
        List<CategoryBudgetDto> cats = new ArrayList<>();
        BigDecimal allocatedTotal = BigDecimal.ZERO;
        List<String> warnings = new ArrayList<>();
        for (ExpenseCategory c : ExpenseCategory.values()) {
            BigDecimal a = allocated.getOrDefault(c, BigDecimal.ZERO);
            BigDecimal s = spent.getOrDefault(c, BigDecimal.ZERO);
            allocatedTotal = allocatedTotal.add(a);
            BigDecimal util = MoneyUtils.percent(s, a);
            cats.add(new CategoryBudgetDto(c, MoneyUtils.scale(a), MoneyUtils.scale(s), MoneyUtils.scale(a.subtract(s)), util));
            if (a.signum() > 0 && s.compareTo(a) > 0) {
                warnings.add(pretty(c) + " is over its allocation by " + MoneyUtils.scale(s.subtract(a)) + " " + trip.getCurrency());
            }
        }
        BigDecimal budget = trip.getTotalBudget();
        BigDecimal util = MoneyUtils.percent(total, budget);
        if (budget.signum() > 0) {
            if (total.compareTo(budget) > 0) {
                warnings.add(0, "Total spending exceeds the trip budget by " + MoneyUtils.scale(total.subtract(budget)) + " " + trip.getCurrency());
            } else if (util.compareTo(BigDecimal.valueOf(80)) >= 0) {
                warnings.add(0, "You have used " + util + "% of your total budget");
            }
        }
        if (allocatedTotal.compareTo(budget) > 0 && budget.signum() > 0) {
            warnings.add("Category allocations (" + MoneyUtils.scale(allocatedTotal) + ") exceed the total budget");
        }
        String rateNote = fallbackUsed ? "Some expenses were converted using approximate demo exchange rates (not live market rates)."
                : staleUsed ? "Some expenses were converted using admin-configured exchange rates (not live market rates)."
                : "All amounts are shown in " + trip.getCurrency() + " using the rate stored when each expense was recorded.";
        List<DailySpendDto> dailyDtos = daily.entrySet().stream()
                .map(en -> new DailySpendDto(en.getKey(), MoneyUtils.scale(en.getValue()))).toList();
        return new BudgetSummaryDto(trip.getId(), trip.getCurrency(), MoneyUtils.scale(budget), MoneyUtils.scale(total),
                MoneyUtils.scale(budget.subtract(total)), util, MoneyUtils.scale(allocatedTotal), cats, warnings,
                dailyDtos, expenses.size(), rateNote);
    }

    private static String pretty(ExpenseCategory c) {
        String s = c.name().replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    @Override
    @Transactional
    public BudgetSummaryDto setAllocations(Long tripId, BudgetAllocationRequest req, UserPrincipal user) {
        Trip trip = access.requireEdit(tripId, user);
        if (req.totalBudget() != null) {
            trip.setTotalBudget(MoneyUtils.scale(req.totalBudget()));
        }
        allocationRepository.deleteByTripId(tripId);
        allocationRepository.flush();
        Set<ExpenseCategory> seen = EnumSet.noneOf(ExpenseCategory.class);
        for (AllocationEntry a : req.allocations()) {
            if (!seen.add(a.category())) {
                throw new BadRequestException("Duplicate allocation for " + a.category());
            }
            if (a.amount().signum() == 0) {
                continue;
            }
            TripBudgetAllocation alloc = new TripBudgetAllocation();
            alloc.setTrip(trip);
            alloc.setCategory(a.category());
            alloc.setAmount(MoneyUtils.scale(a.amount()));
            allocationRepository.save(alloc);
        }
        allocationRepository.flush();
        updateBudgetWarningLevel(trip);
        return summarize(trip);
    }

    @Override
    @Transactional(readOnly = true)
    public BalancesResponse balances(Long tripId, UserPrincipal user) {
        Trip trip = access.requireView(tripId, user);
        List<TripMember> members = memberRepository.findByTripIdWithUser(tripId);
        Map<Long, String> names = new LinkedHashMap<>();
        members.forEach(m -> names.put(m.getUser().getId(), m.getUser().getFullName()));
        List<SplitCalculator.ExpenseEntry> entries = new ArrayList<>();
        for (Expense e : expenseRepository.findByTripIdWithSplits(tripId)) {
            Map<Long, BigDecimal> shares = new LinkedHashMap<>();
            e.getSplits().forEach(s -> {
                shares.merge(s.getUser().getId(), s.getShareAmount(), BigDecimal::add);
                names.putIfAbsent(s.getUser().getId(), s.getUser().getFullName());
            });
            names.putIfAbsent(e.getPaidBy().getId(), e.getPaidBy().getFullName());
            entries.add(new SplitCalculator.ExpenseEntry(e.getPaidBy().getId(), shares));
        }
        List<SplitCalculator.SettlementEntry> settlements = new ArrayList<>();
        for (ExpenseSettlement s : settlementRepository.findByTripId(tripId)) {
            settlements.add(new SplitCalculator.SettlementEntry(s.getFromUser().getId(), s.getToUser().getId(), s.getAmount()));
            names.putIfAbsent(s.getFromUser().getId(), s.getFromUser().getFullName());
            names.putIfAbsent(s.getToUser().getId(), s.getToUser().getFullName());
        }
        Map<Long, SplitCalculator.Balance> balances = SplitCalculator.balances(names.keySet(), entries, settlements);
        List<BalanceDto> dtos = balances.values().stream()
                .map(b -> new BalanceDto(b.userId(), names.get(b.userId()), b.paid(), b.owed(), b.settlementsPaid(),
                        b.settlementsReceived(), b.net())).toList();
        List<DebtDto> debts = SplitCalculator.simplifyDebts(balances).stream()
                .map(d -> new DebtDto(d.fromUserId(), names.get(d.fromUserId()), d.toUserId(), names.get(d.toUserId()), d.amount()))
                .toList();
        return new BalancesResponse(trip.getCurrency(), dtos, debts);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SettlementDto> settlements(Long tripId, UserPrincipal user) {
        access.requireView(tripId, user);
        return settlementRepository.findByTripId(tripId).stream().map(DtoMapper::toSettlementDto).toList();
    }

    @Override
    @Transactional
    public SettlementDto recordSettlement(Long tripId, SettlementRequest req, UserPrincipal user) {
        Trip trip = access.requireEdit(tripId, user);
        if (req.fromUserId().equals(req.toUserId())) {
            throw new BadRequestException("A member cannot settle with themselves");
        }
        if (!access.isMember(tripId, req.fromUserId()) || !access.isMember(tripId, req.toUserId())) {
            throw new BadRequestException("Both people must be members of this trip");
        }
        boolean owner = access.roleOf(tripId, user.getId()).map(r -> r == MemberRole.OWNER).orElse(false);
        if (!owner && !user.getId().equals(req.fromUserId()) && !user.getId().equals(req.toUserId())) {
            throw new ForbiddenException("You can only record settlements you are part of");
        }
        ExpenseSettlement s = new ExpenseSettlement();
        s.setTrip(trip);
        s.setFromUser(userRepository.getReferenceById(req.fromUserId()));
        s.setToUser(userRepository.getReferenceById(req.toUserId()));
        s.setAmount(MoneyUtils.scale(req.amount()));
        s.setCurrency(trip.getCurrency());
        s.setNotes(req.notes());
        s.setCreatedBy(userRepository.getReferenceById(user.getId()));
        settlementRepository.save(s);
        Long other = user.getId().equals(req.fromUserId()) ? req.toUserId() : req.fromUserId();
        notificationService.notifyUserId(other, NotificationType.EXPENSE_UPDATE, "Settlement recorded",
                user.getFullName() + " recorded a settlement of " + s.getAmount() + " " + trip.getCurrency()
                        + " on \"" + trip.getName() + "\".", "/app/trips/" + tripId + "/split", "TRIP", tripId);
        return DtoMapper.toSettlementDto(settlementRepository.findById(s.getId()).orElse(s));
    }

    @Override
    @Transactional
    public void deleteSettlement(Long tripId, Long settlementId, UserPrincipal user) {
        access.requireEdit(tripId, user);
        ExpenseSettlement s = settlementRepository.findById(settlementId)
                .filter(x -> x.getTrip().getId().equals(tripId))
                .orElseThrow(() -> NotFoundException.of("Settlement", settlementId));
        boolean owner = access.roleOf(tripId, user.getId()).map(r -> r == MemberRole.OWNER).orElse(false);
        if (!owner && !s.getCreatedBy().getId().equals(user.getId())) {
            throw new ForbiddenException("Only the owner or the person who recorded it can delete a settlement");
        }
        settlementRepository.delete(s);
    }

    @Override
    @Transactional
    public Expense recordBookingExpense(BookingRecord b, ExpenseCategory category, User paidBy) {
        if (b.getTrip() == null) {
            throw new BadRequestException("NO_TRIP", "Link this booking to a trip before recording it as an expense");
        }
        if (b.getAmount() == null || b.getAmount().signum() <= 0) {
            throw new BadRequestException("NO_AMOUNT", "Add the amount you paid before recording it as an expense");
        }
        Optional<Expense> existing = expenseRepository.findFirstByBookingRecordId(b.getId());
        if (existing.isPresent()) {
            return existing.get();
        }
        Trip trip = b.getTrip();
        CurrencyService.RateQuote quote = currencyService.quote(b.getCurrency(), trip.getCurrency());
        Expense e = new Expense();
        e.setTrip(trip);
        e.setBookingRecord(b);
        e.setPaidBy(paidBy == null ? b.getUser() : paidBy);
        e.setCreatedBy(b.getUser());
        String ref = b.getReferenceNumber() == null || b.getReferenceNumber().isBlank() ? "" : " (" + b.getReferenceNumber() + ")";
        e.setTitle(b.getTitle() + ref);
        e.setCategory(category != null ? category
                : b.getBookingType() == BookingType.HOTEL ? ExpenseCategory.ACCOMMODATION
                : b.getBookingType() == BookingType.ACTIVITY ? ExpenseCategory.ACTIVITIES
                : b.getBookingType() == BookingType.CAB ? ExpenseCategory.LOCAL_TRANSPORT
                : b.getBookingType() == BookingType.OTHER ? ExpenseCategory.MISCELLANEOUS : ExpenseCategory.TRANSPORT);
        e.setAmount(b.getAmount());
        e.setCurrency(b.getCurrency());
        e.setAmountInTripCurrency(CurrencyService.convert(b.getAmount(), quote));
        e.setExchangeRate(quote.rate());
        e.setRateSource(quote.source());
        e.setRateTimestamp(quote.timestamp());
        e.setExpenseDate(b.getStartAt() != null ? b.getStartAt().toLocalDate() : LocalDate.now());
        e.setNotes("Recorded from your booking record. TravelMate did not process this payment.");
        e.setSplitType(SplitType.NONE);
        Expense saved = expenseRepository.save(e);
        expenseRepository.flush();
        updateBudgetWarningLevel(tripRepository.findById(trip.getId()).orElse(trip));
        return saved;
    }

    private Expense findExpense(Long id) {
        return expenseRepository.findById(id).orElseThrow(() -> NotFoundException.of("Expense", id));
    }

    @SuppressWarnings("unused")
    private static Set<Long> ids(Collection<TripMember> members) {
        return members.stream().map(m -> m.getUser().getId()).collect(Collectors.toSet());
    }
}
