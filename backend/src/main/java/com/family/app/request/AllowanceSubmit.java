package com.family.app.request;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record AllowanceSubmit(
        @NotNull(message = "멱등성 키가 필요해요.") UUID idempotencyKey,
        @NotNull(message = "금액을 적어주세요.")
        @Positive(message = "금액은 1원 이상이어야 해요.")
        @Max(value = 100_000_000, message = "금액이 너무 커요.") Long amount,
        @NotBlank(message = "어디에 쓸지 적어주세요.")
        @Size(max = 500, message = "사유는 500자까지 적을 수 있어요.") String reason,
        Instant neededBy,
        Long previousRequestId) {
}
