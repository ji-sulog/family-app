package com.family.app.memo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** version은 고치기 전에 보고 있던 메모의 것이다. */
record MemoEdit(
        @NotNull(message = "메모를 다시 열고 고쳐주세요.") Integer version,
        @NotBlank(message = "메모를 적어주세요.")
        @Size(max = 2000, message = "메모는 2,000자까지 적을 수 있어요.") String body) {
}
