package com.family.app.member;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MemberRegister(
        @NotBlank(message = "이름을 적어주세요.")
        @Size(max = 30, message = "이름은 30자까지 적을 수 있어요.") String name,
        @NotNull(message = "살림지기인지 구성원인지 골라주세요.") Role role,
        LocalDate birthDate) {
}
