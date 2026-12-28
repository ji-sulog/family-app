package com.family.app.memo;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record MemoWrite(
        @NotNull(message = "멱등성 키가 필요해요.") UUID idempotencyKey,
        @NotBlank(message = "메모를 적어주세요.")
        @Size(max = 2000, message = "메모는 2,000자까지 적을 수 있어요.") String body) {
}
