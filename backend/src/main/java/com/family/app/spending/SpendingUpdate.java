package com.family.app.spending;

import java.util.Map;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** 보낸 항목만 고친다. 정기 용돈의 키는 자녀 ID다. */
public record SpendingUpdate(
        @NotNull Map<@NotNull ExpenseCategory, @NotNull @PositiveOrZero(message = "금액은 0원 이상이어야 해요.")
            @Max(value = 1_000_000_000, message = "금액이 너무 커요.") Long> expenses,
        @NotNull Map<@NotNull Long, @NotNull @PositiveOrZero(message = "금액은 0원 이상이어야 해요.")
            @Max(value = 1_000_000_000, message = "금액이 너무 커요.") Long> regularAllowances) {
}
