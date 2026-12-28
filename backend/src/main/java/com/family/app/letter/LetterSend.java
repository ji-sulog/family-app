package com.family.app.letter;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 새 편지면 recipientIds를, 답장이면 replyToId만 보낸다. arriveOn이 없으면 바로 도착한다. */
public record LetterSend(
        @NotNull(message = "멱등성 키가 필요해요.") UUID idempotencyKey,
        @NotBlank(message = "편지를 적어주세요.")
        @Size(max = 2000, message = "편지는 2,000자까지 적을 수 있어요.") String body,
        @Size(max = 20, message = "받는 사람이 너무 많아요.") Set<@NotNull(message = "받는 사람을 골라주세요.") Long> recipientIds,
        Long replyToId,
        LocalDate arriveOn) {

    public LetterSend {
        recipientIds = recipientIds == null ? Set.of() : recipientIds;
    }
}
