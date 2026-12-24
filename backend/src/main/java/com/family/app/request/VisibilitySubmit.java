package com.family.app.request;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record VisibilitySubmit(
        @NotNull(message = "멱등성 키가 필요해요.") UUID idempotencyKey,
        @NotBlank(message = "왜 더 보고 싶은지 적어주세요.")
        @Size(max = 500, message = "이유는 500자까지 적을 수 있어요.") String reason,
        Long previousRequestId) {
}
