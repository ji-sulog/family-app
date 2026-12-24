package com.family.app.spending;

import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.family.app.allowance.AllowanceEntryRepository;
import com.family.app.allowance.AllowanceEntryRepository.MonthlyAllowance;
import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;
import com.family.app.member.Role;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class SpendingService {

    private final FamilyExpenseRepository expenses;
    private final AllowanceEntryRepository allowances;
    private final MemberRepository members;

    SpendingService(FamilyExpenseRepository expenses, AllowanceEntryRepository allowances, MemberRepository members) {
        this.expenses = expenses;
        this.allowances = allowances;
        this.members = members;
    }

    @Transactional(readOnly = true)
    SpendingView view(Member me, YearMonth month) {
        requireSupported(month);
        boolean seesAll = me.seesAllSpending();
        List<SpendingView.Expense> visible = expenses(me.getFamilyId(), month,
                seesAll ? Arrays.asList(ExpenseCategory.values()) : ExpenseCategory.shared());
        // 형제끼리는 서로의 용돈을 보지 못한다
        List<SpendingView.Allowance> visibleAllowances = allowances(me.isParent() ? children(me) : List.of(me), month);
        Long total = seesAll ? total(visible, visibleAllowances) : null;
        return new SpendingView(month, me.getVisibility(), visible, visibleAllowances, total);
    }

    @Transactional
    void update(Member me, YearMonth month, SpendingUpdate update) {
        requireSupported(month);
        if (!me.isParent()) {
            throw new DomainException(Kind.FORBIDDEN, "살림은 부모만 적을 수 있어요.");
        }
        Set<Long> children = children(me).stream().map(Member::getId).collect(Collectors.toSet());
        if (!children.containsAll(update.regularAllowances().keySet())) {
            throw new DomainException(Kind.INVALID, "우리 집 자녀에게만 용돈을 적을 수 있어요.");
        }
        // 동시에 저장해도 교착이 생기지 않게 늘 같은 순서로 쓴다
        new TreeMap<>(update.expenses()).forEach((category, amount) ->
                expenses.upsert(me.getFamilyId(), month.toString(), category.name(), amount));
        new TreeMap<>(update.regularAllowances()).forEach((childId, amount) ->
                allowances.upsertRegular(childId, month.toString(), amount));
    }

    private List<SpendingView.Expense> expenses(Long familyId, YearMonth month, List<ExpenseCategory> categories) {
        Map<ExpenseCategory, Long> amounts = expenses
                .findByFamilyIdAndExpenseMonthAndCategoryIn(familyId, month.toString(), categories).stream()
                .collect(Collectors.toMap(FamilyExpense::getCategory, FamilyExpense::getAmount));
        return categories.stream().map(c -> new SpendingView.Expense(c, c.label(), amounts.get(c))).toList();
    }

    private List<SpendingView.Allowance> allowances(List<Member> children, YearMonth month) {
        Map<Long, MonthlyAllowance> sums = allowances
                .sumByChild(children.stream().map(Member::getId).toList(), month.toString()).stream()
                .collect(Collectors.toMap(MonthlyAllowance::childId, Function.identity()));
        return children.stream().map(child -> {
            MonthlyAllowance sum = sums.getOrDefault(child.getId(), new MonthlyAllowance(child.getId(), 0L, 0L));
            return new SpendingView.Allowance(child.getId(), child.getName(), sum.regular(), sum.requested());
        }).toList();
    }

    private static long total(List<SpendingView.Expense> expenses, List<SpendingView.Allowance> allowances) {
        return expenses.stream().filter(e -> e.amount() != null).mapToLong(SpendingView.Expense::amount).sum()
                + allowances.stream().mapToLong(SpendingView.Allowance::sum).sum();
    }

    private List<Member> children(Member parent) {
        return members.findByFamilyIdAndRoleOrderById(parent.getFamilyId(), Role.CHILD);
    }

    private static void requireSupported(YearMonth month) {
        if (month.getYear() < 2000 || month.getYear() > 2100) {
            throw new DomainException(Kind.INVALID, "볼 수 없는 달이에요.");
        }
    }
}
