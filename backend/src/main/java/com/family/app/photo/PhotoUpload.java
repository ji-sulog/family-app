package com.family.app.photo;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 다른 요청처럼 JSON으로 받는다. multipart는 다른 사이트의 양식으로도 보낼 수 있어 CORS 사전 확인을 거치지 않는다.
 *
 * @param jpeg base64로 적은 JPEG
 */
public record PhotoUpload(
        @NotNull(message = "멱등성 키가 필요해요.") UUID idempotencyKey,
        @Size(max = 200, message = "한마디는 200자까지 적을 수 있어요.") String caption,
        @NotNull(message = "사진을 골라주세요.")
        @Size(min = 1, max = 5_000_000, message = "사진이 너무 커요. 다른 사진을 골라주세요.") byte[] jpeg) {

    public PhotoUpload {
        caption = caption == null ? "" : caption.strip();
    }
}
