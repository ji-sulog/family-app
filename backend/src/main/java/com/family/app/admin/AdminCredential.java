package com.family.app.admin;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** 환경 변수로만 받는 관리자의 아이디와 비밀번호 해시. 하나라도 비어 있으면 아무도 관리자가 될 수 없다. */
@Component
class AdminCredential {

    private final String loginId;
    private final String passwordHash;
    private final PasswordEncoder encoder;

    AdminCredential(@Value("${APP_ADMIN_LOGIN_ID:}") String loginId,
            @Value("${APP_ADMIN_PASSWORD_HASH:}") String passwordHash, PasswordEncoder encoder) {
        this.loginId = loginId;
        this.passwordHash = passwordHash;
        this.encoder = encoder;
    }

    boolean isEnabled() {
        return !loginId.isBlank() && !passwordHash.isBlank();
    }

    boolean matches(String loginId, String password) {
        // 아이디가 틀려도 비밀번호를 비교해서, 걸린 시간으로 아이디를 짐작하지 못하게 한다
        return encoder.matches(password, passwordHash) & this.loginId.equals(loginId);
    }

    LoginAdmin login() {
        return new LoginAdmin(UUID.nameUUIDFromBytes((loginId + ":" + passwordHash).getBytes(StandardCharsets.UTF_8)));
    }

    boolean accepts(Object principal) {
        return isEnabled() && login().equals(principal);
    }
}
