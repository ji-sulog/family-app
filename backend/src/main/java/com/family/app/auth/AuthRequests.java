package com.family.app.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

final class AuthRequests {

    private static final String LOGIN_ID = "[a-z0-9_]{4,20}";
    private static final String LOGIN_ID_MESSAGE = "아이디는 영문 소문자, 숫자, _로 4~20자예요.";
    // BCrypt는 72바이트까지만 쓰므로 한 글자가 1바이트인 문자만 받는다
    private static final String PASSWORD = "[\\x21-\\x7E]{8,64}";
    private static final String PASSWORD_MESSAGE = "비밀번호는 영문, 숫자, 기호로 8~64자예요.";
    private static final String PIN = "(?!(\\d)\\1{3}$)(?!1234$)\\d{4}";
    private static final String PIN_MESSAGE = "숫자 4자리를 적어주세요. 0000이나 1234처럼 쉬운 번호는 안 돼요.";
    private static final String TOKEN_MESSAGE = "초대 링크를 확인해주세요.";

    record CreateFamily(
            @NotBlank(message = "가족 이름을 적어주세요.")
            @Size(max = 50, message = "가족 이름은 50자까지 적을 수 있어요.") String familyName,
            @NotBlank(message = "이름을 적어주세요.")
            @Size(max = 30, message = "이름은 30자까지 적을 수 있어요.") String name,
            @NotNull(message = LOGIN_ID_MESSAGE) @Pattern(regexp = LOGIN_ID, message = LOGIN_ID_MESSAGE) String loginId,
            @NotNull(message = PASSWORD_MESSAGE) @Pattern(regexp = PASSWORD, message = PASSWORD_MESSAGE) String password,
            @NotNull(message = PIN_MESSAGE) @Pattern(regexp = PIN, message = PIN_MESSAGE) String pin) {
    }

    record OpenInvitation(@NotBlank(message = TOKEN_MESSAGE) @Size(max = 100, message = TOKEN_MESSAGE) String token) {
    }

    record Join(
            @NotBlank(message = TOKEN_MESSAGE) @Size(max = 100, message = TOKEN_MESSAGE) String token,
            @NotNull(message = PIN_MESSAGE) @Pattern(regexp = PIN, message = PIN_MESSAGE) String pin) {
    }

    /** @param current 지금 비밀번호. 방금 새 링크로 들어왔으면 없어도 된다. */
    record ChangePassword(
            @Size(max = 64, message = "지금 비밀번호를 확인해주세요.") String current,
            @NotNull(message = PASSWORD_MESSAGE) @Pattern(regexp = PASSWORD, message = PASSWORD_MESSAGE) String password) {
    }

    record Unlock(@NotNull(message = "숫자 4자리를 적어주세요.") @Size(max = 4, message = "숫자 4자리를 적어주세요.") String pin) {
    }

    record Login(
            @NotBlank(message = "아이디를 적어주세요.") @Size(max = 100, message = "아이디를 확인해주세요.") String loginId,
            @NotBlank(message = "비밀번호를 적어주세요.") @Size(max = 64, message = "비밀번호를 확인해주세요.") String password,
            @NotNull(message = PIN_MESSAGE) @Pattern(regexp = PIN, message = PIN_MESSAGE) String pin) {
    }

    private AuthRequests() {
    }
}
