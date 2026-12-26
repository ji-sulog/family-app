package com.family.app.spending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Future;

import com.family.app.IntegrationTest;
import com.family.app.common.DomainException;
import com.family.app.member.Member;
import com.family.app.member.Role;
import com.family.app.request.Decision;
import com.family.app.request.DecisionService;
import com.family.app.request.RequestService;
import com.family.app.spending.SpendingUpdate.Change;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SpendingTest extends IntegrationTest {

    static final YearMonth MONTH = YearMonth.now(ZoneId.of("Asia/Seoul"));
    static final String URI = "/api/spending/" + MONTH;

    @Autowired
    SpendingService spending;
    @Autowired
    RequestService requestService;
    @Autowired
    DecisionService decisionService;

    void save(Map<ExpenseCategory, Long> expenses, Map<Long, Long> regular) {
        update(spending, expenses, regular);
    }

    /** 지금 저장된 금액을 보고 고친 것처럼 보낸다. */
    static void update(SpendingService spending, Map<ExpenseCategory, Long> expenses, Map<Long, Long> regular) {
        Member mom = new Member(MOM, 1L, Role.KEEPER, "엄마", null, null);
        SpendingView now = spending.view(mom, MONTH);
        Map<ExpenseCategory, Change> expenseChanges = new HashMap<>();
        now.expenses().forEach(e -> {
            if (expenses.containsKey(e.category())) {
                expenseChanges.put(e.category(), new Change(e.amount(), expenses.get(e.category())));
            }
        });
        Map<Long, Change> regularChanges = new HashMap<>();
        now.allowances().forEach(a -> {
            if (regular.containsKey(a.memberId())) {
                regularChanges.put(a.memberId(), new Change(a.regular(), regular.get(a.memberId())));
            }
        });
        spending.update(mom, MONTH, new SpendingUpdate(expenseChanges, regularChanges));
    }

    private static SpendingUpdate living(Long seen, Long amount) {
        return new SpendingUpdate(Map.of(ExpenseCategory.LIVING, new Change(seen, amount)), Map.of());
    }

    @Test
    void 승인된_용돈과_정기_용돈이_내_용돈에_함께_합산된다() {
        save(Map.of(), Map.of(MINJUN, 50_000L, SEOYEON, 10_000L));
        for (int i = 0; i < 2; i++) {
            Long id = requestService.submit(member(MINJUN), allowance(UUID.randomUUID())).id();
            decisionService.decide(member(MOM), id, Decision.APPROVED, null);
        }
        Long rejected = requestService.submit(member(MINJUN), allowance(UUID.randomUUID())).id();
        decisionService.decide(member(DAD), rejected, Decision.REJECTED, "이미 받았잖아");

        assertThat(spending.view(member(MINJUN), MONTH).allowances())
                .containsExactly(new SpendingView.Allowance(MINJUN, "민준", 50_000, 6_000));
        assertThat(spending.view(member(MINJUN), MONTH.plusMonths(1)).allowances())
                .containsExactly(new SpendingView.Allowance(MINJUN, "민준", 0, 0));
    }

    @Test
    void 살림지기는_모든_항목과_구성원별_용돈과_합계를_본다() {
        save(Map.of(ExpenseCategory.LIVING, 1_200_000L, ExpenseCategory.TRAVEL, 320_000L), Map.of(MINJUN, 50_000L));

        SpendingView view = spending.view(member(DAD), MONTH);

        assertThat(view.expenses()).hasSize(ExpenseCategory.values().length)
                .contains(new SpendingView.Expense(ExpenseCategory.LIVING, "생활비", 1_200_000L),
                        new SpendingView.Expense(ExpenseCategory.EDUCATION, "교육비", null));
        assertThat(view.allowances()).hasSize(2);
        assertThat(view.total()).isEqualTo(1_570_000);
    }

    @Test
    void 다시_저장하면_보낸_항목만_고쳐지고_쌓이지_않는다() {
        save(Map.of(ExpenseCategory.LIVING, 100L, ExpenseCategory.TRAVEL, 200L), Map.of(MINJUN, 300L));
        save(Map.of(ExpenseCategory.LIVING, 150L), Map.of(MINJUN, 0L));

        assertThat(spending.view(member(MOM), MONTH).total()).isEqualTo(350);
        assertThat(count("family_expense")).isEqualTo(2);
        assertThat(count("allowance_entry")).isEqualTo(1);
    }

    @RepeatedTest(5)
    void 살림지기_둘이_같은_달을_동시에_처음_적어도_한_줄만_남는다() throws Exception {
        var mom = member(MOM);
        var dad = member(DAD);
        var update = new SpendingUpdate(
                Map.of(ExpenseCategory.LIVING, new Change(null, 100L), ExpenseCategory.ETC, new Change(null, 5L)),
                Map.of(MINJUN, new Change(0L, 1L), SEOYEON, new Change(0L, 2L)));

        var results = together(
                () -> { spending.update(mom, MONTH, update); return null; },
                () -> { spending.update(dad, MONTH, update); return null; });

        assertThat(results).allMatch(r -> r.state() == Future.State.SUCCESS);
        assertThat(count("family_expense")).isEqualTo(2);
        assertThat(count("allowance_entry")).isEqualTo(2);
    }

    @RepeatedTest(5)
    void 살림지기_둘이_같은_칸을_다른_금액으로_동시에_고치면_한쪽만_저장된다() throws Exception {
        var mom = member(MOM);
        var dad = member(DAD);

        var results = together(
                () -> { spending.update(mom, MONTH, living(null, 100L)); return null; },
                () -> { spending.update(dad, MONTH, living(null, 200L)); return null; });

        assertThat(results).filteredOn(r -> r.state() == Future.State.SUCCESS).hasSize(1);
        assertThat(results).filteredOn(r -> r.state() == Future.State.FAILED).singleElement()
                .satisfies(r -> assertThat(r.exceptionNow()).isInstanceOf(DomainException.class));
    }

    @Test
    void 그_사이_다른_살림지기가_고친_칸은_알려주고_다시_보고_저장하면_받아준다() {
        spending.update(member(MOM), MONTH, living(null, 1_000L));

        assertThatThrownBy(() -> spending.update(member(DAD), MONTH, living(null, 2_000L)))
                .isInstanceOf(DomainException.class).hasMessageContaining("생활비 칸을 1,000원으로");
        spending.update(member(DAD), MONTH, living(1_000L, 2_000L));

        // 답을 못 받아 똑같이 다시 보낸 것은 받아준다
        spending.update(member(DAD), MONTH, living(1_000L, 2_000L));
        assertThat(spending.view(member(MOM), MONTH).total()).isEqualTo(2_000);
    }

    @Test
    void 칸을_비우면_0원이_아니라_적지_않은_것이_된다() {
        spending.update(member(MOM), MONTH, living(null, 1_000L));
        spending.update(member(MOM), MONTH, living(1_000L, null));

        assertThat(spending.view(member(MOM), MONTH).expenses())
                .contains(new SpendingView.Expense(ExpenseCategory.LIVING, "생활비", null));
        assertThat(count("family_expense")).isZero();
    }

    @Test
    void 칸마다_마지막으로_고친_사람과_그_전_금액을_살림지기에게만_알려준다() {
        spending.update(member(MOM), MONTH, living(null, 300_000L));
        spending.update(member(DAD), MONTH, living(300_000L, 350_000L));
        // 같은 금액을 다시 보낸 것은 고친 것이 아니다
        spending.update(member(MOM), MONTH, living(350_000L, 350_000L));
        spending.update(member(MOM), MONTH, new SpendingUpdate(Map.of(), Map.of(MINJUN, new Change(0L, 50_000L))));

        assertThat(spending.view(member(MOM), MONTH).lastChanges())
                .extracting(SpendingView.LastChange::category, SpendingView.LastChange::memberId,
                        SpendingView.LastChange::by, SpendingView.LastChange::before)
                .containsExactlyInAnyOrder(tuple(ExpenseCategory.LIVING, null, "아빠", 300_000L),
                        tuple(null, MINJUN, "엄마", 0L));
        assertThat(count("spending_change")).isEqualTo(3);

        // 지운 칸도 누가 지웠는지 남는다
        spending.update(member(DAD), MONTH, living(350_000L, null));
        assertThat(spending.view(member(MOM), MONTH).lastChanges())
                .anySatisfy(c -> assertThat(c.before()).isEqualTo(350_000L));
        assertThat(spending.view(member(MOM), MONTH.plusMonths(1)).lastChanges()).isEmpty();
        assertThat(spending.view(member(NEIGHBOR), MONTH).lastChanges()).isEmpty();
        assertThat(spending.view(member(MINJUN), MONTH).lastChanges()).isEmpty();
        assertThat(spending.view(member(SEOYEON), MONTH).lastChanges()).isEmpty();
    }

    @Test
    void 구성원나_다른_가족은_우리_집_살림을_고칠_수_없다() {
        String living = "{\"expenses\": {\"LIVING\": {\"amount\": 100}}, \"regularAllowances\": {}}";
        assertThat(put(MINJUN, URI, living)).hasStatus(403);
        assertThat(put(NEIGHBOR, URI, "{\"expenses\": {}, \"regularAllowances\": {\"3\": {\"amount\": 100}}}")).hasStatus(400);
        assertThat(put(MOM, URI, "{\"expenses\": {}, \"regularAllowances\": {\"2\": {\"amount\": 100}}}")).hasStatus(400);
        assertThat(put(MOM, URI, "{\"expenses\": {\"LIVING\": {\"amount\": -1}}, \"regularAllowances\": {}}")).hasStatus(400);
        assertThat(put(MOM, URI, "{\"expenses\": {\"SECRET\": {\"amount\": 1}}, \"regularAllowances\": {}}")).hasStatus(400);
        assertThat(count("family_expense")).isZero();

        assertThat(put(MOM, URI, living)).hasStatusOk();
        assertThat(get(NEIGHBOR, URI)).bodyJson().extractingPath("$.total").isEqualTo(0);
    }

    @Test
    void 이상한_달은_거절한다() {
        assertThat(get(MOM, "/api/spending/2026-13")).hasStatus(400);
        assertThat(get(MOM, "/api/spending/1999-12")).hasStatus(400);
    }
}
