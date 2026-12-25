package com.family.app.admin;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import com.family.app.auth.LoginSession;
import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
class AdminLoginController {

    private static final Duration LOCK = Duration.ofMinutes(10);
    private static final Duration IDLE = Duration.ofMinutes(30);

    // BCrypt는 72바이트까지만 비교한다
    record LoginBody(
            @NotBlank(message = "아이디를 적어주세요.") @Size(max = 100, message = "아이디를 확인해주세요.") String loginId,
            @NotBlank(message = "비밀번호를 적어주세요.") @Size(max = 72, message = "비밀번호를 확인해주세요.") String password) {
    }

    private final AdminCredential credential;
    private final AdminLockRepository lock;
    private final LoginSession session;
    private final Clock clock;

    AdminLoginController(AdminCredential credential, AdminLockRepository lock, LoginSession session, Clock clock) {
        this.credential = credential;
        this.lock = lock;
        this.session = session;
        this.clock = clock;
    }

    /** 틀린 횟수를 남겨야 하므로 트랜잭션을 걸지 않는다. 예외로 롤백되면 횟수도 사라진다. */
    @PostMapping("/api/admin/login")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void login(@Valid @RequestBody LoginBody body, HttpServletRequest req, HttpServletResponse res) {
        if (!credential.isEnabled()) {
            throw wrong();
        }
        Instant now = clock.instant();
        if (lock.useTry(now, now.plus(LOCK)) == 0) {
            throw new DomainException(Kind.TOO_MANY, "여러 번 틀려서 잠시 잠겼어요. 10분 뒤에 다시 해주세요.");
        }
        if (!credential.matches(body.loginId().strip(), body.password())) {
            throw wrong();
        }
        lock.clearFailures();
        session.begin(credential.login(), req, res);
        // 이 세션에만 건다. 가족의 세션은 설정(spring.session.timeout)을 그대로 따른다
        req.getSession().setMaxInactiveInterval((int) IDLE.toSeconds());
    }

    @PostMapping("/api/admin/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(HttpServletRequest req) {
        session.end(req);
    }

    private static DomainException wrong() {
        return new DomainException(Kind.UNAUTHENTICATED, "아이디나 비밀번호가 맞지 않아요.");
    }
}
