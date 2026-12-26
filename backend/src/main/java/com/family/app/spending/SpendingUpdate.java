package com.family.app.spending;

import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** 보낸 항목만 고친다. 정기 용돈의 키는 구성원 ID다. */
public record SpendingUpdate(
        @NotNull Map<@NotNull ExpenseCategory, @NotNull @Valid Change> expenses,
        @NotNull Map<@NotNull Long, @NotNull @Valid Change> regularAllowances) {

    /**
     * @param seen 고치기 전에 화면에서 본 금액. 그 사이 다른 살림지기가 고쳤는지 확인한다.
     * @param amount 새 금액. null이면 적은 것을 지운다.
     */
    public record Change(Long seen, @PositiveOrZero(message = "금액은 0원 이상이어야 해요.")
            @Max(value = 1_000_000_000, message = "금액이 너무 커요.") Long amount) {
    }
}
