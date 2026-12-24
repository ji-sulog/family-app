package com.family.app.spending;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Future;

import com.family.app.IntegrationTest;
import com.family.app.request.Decision;
import com.family.app.request.DecisionService;
import com.family.app.request.RequestService;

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
        spending.update(member(MOM), MONTH, new SpendingUpdate(expenses, regular));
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
    void 부모는_모든_항목과_자녀별_용돈과_합계를_본다() {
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
    void 부모_둘이_같은_달을_동시에_처음_적어도_한_줄만_남는다() throws Exception {
        var mom = member(MOM);
        var dad = member(DAD);
        var update = new SpendingUpdate(Map.of(ExpenseCategory.LIVING, 100L, ExpenseCategory.ETC, 5L), Map.of(MINJUN, 1L, SEOYEON, 2L));

        var results = together(
                () -> { spending.update(mom, MONTH, update); return null; },
                () -> { spending.update(dad, MONTH, update); return null; });

        assertThat(results).allMatch(r -> r.state() == Future.State.SUCCESS);
        assertThat(count("family_expense")).isEqualTo(2);
        assertThat(count("allowance_entry")).isEqualTo(2);
    }

    @Test
    void 자녀나_다른_가족은_우리_집_살림을_고칠_수_없다() {
        String living = "{\"expenses\": {\"LIVING\": 100}, \"regularAllowances\": {}}";
        assertThat(put(MINJUN, URI, living)).hasStatus(403);
        assertThat(put(NEIGHBOR, URI, "{\"expenses\": {}, \"regularAllowances\": {\"3\": 100}}")).hasStatus(400);
        assertThat(put(MOM, URI, "{\"expenses\": {}, \"regularAllowances\": {\"2\": 100}}")).hasStatus(400);
        assertThat(put(MOM, URI, "{\"expenses\": {\"LIVING\": -1}, \"regularAllowances\": {}}")).hasStatus(400);
        assertThat(put(MOM, URI, "{\"expenses\": {\"SECRET\": 1}, \"regularAllowances\": {}}")).hasStatus(400);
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
