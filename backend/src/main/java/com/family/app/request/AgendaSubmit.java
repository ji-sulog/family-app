package com.family.app.request;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AgendaSubmit(
        @NotNull(message = "멱등성 키가 필요해요.") UUID idempotencyKey,
        @NotBlank(message = "제목을 적어주세요.")
        @Size(max = 100, message = "제목은 100자까지 적을 수 있어요.") String title,
        @NotBlank(message = "이유를 적어주세요.")
        @Size(max = 500, message = "이유는 500자까지 적을 수 있어요.") String reason,
        @NotEmpty(message = "결정할 사람을 골라주세요.")
        @Size(max = 20, message = "결정할 사람이 너무 많아요.") Set<@NotNull(message = "결정할 사람을 골라주세요.") Long> approverIds,
        boolean openToFamily,
        Long previousRequestId) {
}
