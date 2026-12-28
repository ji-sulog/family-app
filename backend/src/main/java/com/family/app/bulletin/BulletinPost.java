package com.family.app.bulletin;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** @param showUntil 이날까지 홈에 보인다 */
record BulletinPost(
        @NotNull(message = "멱등성 키가 필요해요.") UUID idempotencyKey,
        @NotBlank(message = "알릴 내용을 적어주세요.")
        @Size(max = 200, message = "공지는 200자까지 적을 수 있어요.") String body,
        @NotNull(message = "언제까지 붙여둘지 골라주세요.") LocalDate showUntil) {

    BulletinPost {
        body = body == null ? null : body.strip();
    }
}
