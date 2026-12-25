package com.family.app.spending;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;

import com.family.app.member.Visibility;

/**
 * 보는 사람에게 허용된 것만 담는다. 가린 항목은 "가려짐"으로 표시하지 않고 아예 넣지 않는다.
 *
 * @param visibility 자녀가 지금 보고 있는 범위. 부모에게는 null이다.
 * @param total 보이는 항목의 합. 공동 지출만 보는 자녀에게는 null이다.
 * @param lastChanges 칸마다 마지막으로 고친 기록. 고칠 수 있는 부모에게만 담고, 자녀에게는 비워둔다.
 */
public record SpendingView(YearMonth month, Visibility visibility, List<Expense> expenses, List<Allowance> allowances, Long total,
        List<LastChange> lastChanges) {

    /** @param amount 아직 적지 않았으면 null */
    public record Expense(ExpenseCategory category, String label, Long amount) {
    }

    /**
     * @param category 지출 칸이면 카테고리, 정기 용돈 칸이면 null
     * @param childId 정기 용돈 칸이면 자녀, 지출 칸이면 null
     * @param before 고치기 전 금액. 적지 않은 칸이었으면 null이다.
     */
    public record LastChange(ExpenseCategory category, Long childId, String by, Long before, Instant at) {
    }

    public record Allowance(Long childId, String name, long regular, long requested) {

        long sum() {
            return regular + requested;
        }
    }
}
