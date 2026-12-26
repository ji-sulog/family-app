package com.family.app.spending;

import java.time.Clock;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.family.app.allowance.AllowanceEntryRepository;
import com.family.app.allowance.AllowanceEntryRepository.MonthlyAllowance;
import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.FamilyRepository;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;
import com.family.app.member.Role;
import com.family.app.spending.SpendingUpdate.Change;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SpendingService {

    private final FamilyExpenseRepository expenses;
    private final SpendingChangeRepository changes;
    private final AllowanceEntryRepository allowances;
    private final MemberRepository members;
    private final FamilyRepository families;
    private final Clock clock;

    SpendingService(FamilyExpenseRepository expenses, SpendingChangeRepository changes, AllowanceEntryRepository allowances,
            MemberRepository members, FamilyRepository families, Clock clock) {
        this.expenses = expenses;
        this.changes = changes;
        this.allowances = allowances;
        this.members = members;
        this.families = families;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    SpendingView view(Member me, YearMonth month) {
        if (me.isKeeper()) {
            return all(me.getFamilyId(), month);
        }
        requireSupported(month);
        boolean seesAll = me.seesAllSpending();
        List<SpendingView.Expense> visible = expenses(me.getFamilyId(), month,
                seesAll ? Arrays.asList(ExpenseCategory.values()) : ExpenseCategory.shared());
        // 형제끼리는 서로의 용돈을 보지 못한다
        List<SpendingView.Allowance> visibleAllowances = allowances(List.of(me), month);
        Long total = seesAll ? total(visible, visibleAllowances) : null;
        return new SpendingView(month, me.getVisibility(), visible, visibleAllowances, total, List.of());
    }

    /** 살림지기가 보는 것과 같은 한 집의 살림. 누가 보는지는 부르는 쪽이 확인한다. */
    @Transactional(readOnly = true)
    public SpendingView everything(Long familyId, YearMonth month) {
        return all(familyId, month);
    }

    private SpendingView all(Long familyId, YearMonth month) {
        requireSupported(month);
        List<SpendingView.Expense> expenses = expenses(familyId, month, Arrays.asList(ExpenseCategory.values()));
        List<Member> receivers = receivers(familyId);
        Set<Long> left = receivers.stream().filter(Member::hasLeft).map(Member::getId).collect(Collectors.toSet());
        List<SpendingView.Allowance> allowances = allowances(receivers, month).stream()
                .filter(a -> a.sum() > 0 || !left.contains(a.memberId())).toList();
        return new SpendingView(month, null, expenses, allowances, total(expenses, allowances),
                changes.findLast(familyId, month.toString()));
    }

    @Transactional
    void update(Member me, YearMonth month, SpendingUpdate update) {
        requireSupported(month);
        me.requireKeeper("살림은 살림지기만 적을 수 있어요.");
        List<Member> receivers = receivers(me.getFamilyId());
        if (!receivers.stream().map(Member::getId).collect(Collectors.toSet()).containsAll(update.regularAllowances().keySet())) {
            throw new DomainException(Kind.INVALID, "우리 집 구성원에게만 용돈을 적을 수 있어요.");
        }
        // 우리 집의 저장을 한 번에 하나씩 처리한다. 아직 없는 줄은 잠글 수 없어서 가족을 잠근다
        families.findByIdForUpdate(me.getFamilyId());
        for (SpendingView.Expense now : expenses(me.getFamilyId(), month, List.copyOf(update.expenses().keySet()))) {
            Change change = update.expenses().get(now.category());
            requireUnchanged(now.label(), now.amount(), change.seen(), change.amount());
            record(me, month, now.category(), null, now.amount(), change.amount());
            if (change.amount() == null) {
                expenses.remove(me.getFamilyId(), month.toString(), now.category());
            } else {
                expenses.upsert(me.getFamilyId(), month.toString(), now.category().name(), change.amount());
            }
        }
        for (SpendingView.Allowance now : allowances(receivers, month)) {
            Change change = update.regularAllowances().get(now.memberId());
            if (change != null) {
                requireUnchanged(now.name() + " 용돈", now.regular(), orZero(change.seen()), orZero(change.amount()));
                record(me, month, null, now.memberId(), now.regular(), orZero(change.amount()));
                allowances.upsertRegular(now.memberId(), month.toString(), orZero(change.amount()));
            }
        }
    }

    /** 이미 같은 금액이면 답을 못 받아 다시 보낸 것일 수 있으므로 받아준다. */
    private static void requireUnchanged(String label, Long now, Long seen, Long amount) {
        if (!Objects.equals(now, seen) && !Objects.equals(now, amount)) {
            throw new DomainException(Kind.CONFLICT, "그 사이 다른 살림지기가 %s 칸을 %s으로 고쳤어요. 그래도 내가 적은 대로 바꾸려면 한 번 더 저장해주세요."
                    .formatted(label, now == null ? "빈칸" : "%,d원".formatted(now)));
        }
    }

    /** 같은 금액을 다시 보낸 것은 고친 것이 아니므로 남기지 않는다. */
    private void record(Member me, YearMonth month, ExpenseCategory category, Long memberId, Long before, Long after) {
        if (!Objects.equals(before, after)) {
            changes.save(new SpendingChange(me, month, category, memberId, before, clock.instant()));
        }
    }

    private static long orZero(Long amount) {
        return amount == null ? 0 : amount;
    }

    private List<SpendingView.Expense> expenses(Long familyId, YearMonth month, List<ExpenseCategory> categories) {
        Map<ExpenseCategory, Long> amounts = expenses
                .findByFamilyIdAndExpenseMonthAndCategoryIn(familyId, month.toString(), categories).stream()
                .collect(Collectors.toMap(FamilyExpense::getCategory, FamilyExpense::getAmount));
        return categories.stream().map(c -> new SpendingView.Expense(c, c.label(), amounts.get(c))).toList();
    }

    private List<SpendingView.Allowance> allowances(List<Member> receivers, YearMonth month) {
        Map<Long, MonthlyAllowance> sums = allowances
                .sumByMember(receivers.stream().map(Member::getId).toList(), month.toString()).stream()
                .collect(Collectors.toMap(MonthlyAllowance::memberId, Function.identity()));
        return receivers.stream().map(receiver -> {
            MonthlyAllowance sum = sums.getOrDefault(receiver.getId(), new MonthlyAllowance(receiver.getId(), 0L, 0L));
            return new SpendingView.Allowance(receiver.getId(), receiver.getName(), sum.regular(), sum.requested());
        }).toList();
    }

    private static long total(List<SpendingView.Expense> expenses, List<SpendingView.Allowance> allowances) {
        return expenses.stream().filter(e -> e.amount() != null).mapToLong(SpendingView.Expense::amount).sum()
                + allowances.stream().mapToLong(SpendingView.Allowance::sum).sum();
    }

    /** 나간 사람도 담는다. 나가기 전에 받은 용돈까지 빼면 지난달 합계가 바뀐다. */
    private List<Member> receivers(Long familyId) {
        return members.findByFamilyIdAndRoleOrderById(familyId, Role.MEMBER);
    }

    private static void requireSupported(YearMonth month) {
        if (month.getYear() < 2000 || month.getYear() > 2100) {
            throw new DomainException(Kind.INVALID, "볼 수 없는 달이에요.");
        }
    }
}
