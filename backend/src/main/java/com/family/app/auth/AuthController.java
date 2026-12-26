package com.family.app.auth;

import java.time.Clock;
import java.time.Duration;
import java.util.function.Supplier;

import com.family.app.auth.AuthService.InvitedView;
import com.family.app.auth.InvitationService.InvitationView;
import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.CurrentMember;
import com.family.app.member.LoginMember;
import com.family.app.member.Member;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

@RestController
class AuthController {

    /** 새 링크로 들어온 때. 비밀번호까지 잊은 사람은 이때부터 잠깐 동안 새로 정할 수 있다. */
    static final String JOINED_AT = "auth.joinedAt";
    private static final Duration JUST_JOINED = Duration.ofMinutes(10);

    private final AuthService authService;
    private final InvitationService invitationService;
    private final LoginSession session;
    private final PinLock pinLock;
    private final Clock clock;

    AuthController(AuthService authService, InvitationService invitationService, LoginSession session,
            PinLock pinLock, Clock clock) {
        this.authService = authService;
        this.invitationService = invitationService;
        this.session = session;
        this.pinLock = pinLock;
        this.clock = clock;
    }

    @PostMapping("/api/auth/families")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void createFamily(@Valid @RequestBody AuthRequests.CreateFamily body, HttpServletRequest req, HttpServletResponse res) {
        session.start(uniqueLoginId(() -> authService.createFamily(body)), req, res);
    }

    @PostMapping("/api/auth/join")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void join(@Valid @RequestBody AuthRequests.Join body, HttpServletRequest req, HttpServletResponse res) {
        session.start(authService.join(body), req, res);
        req.getSession().setAttribute(JOINED_AT, clock.millis());
    }

    /**
     * @param needsCurrent 지금 비밀번호를 먼저 넣어야 하는지
     * @param loginId 아이디까지 잊었으면 비밀번호를 새로 정해도 다음에 못 들어온다. 비밀번호가 없는 사람은 null
     */
    record PasswordView(boolean needsCurrent, String loginId) {
    }

    @GetMapping("/api/password")
    PasswordView password(@CurrentMember Member me, HttpServletRequest req) {
        return new PasswordView(!justJoined(req), authService.loginId(me));
    }

    @PutMapping("/api/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@CurrentMember Member me, @Valid @RequestBody AuthRequests.ChangePassword body,
            HttpServletRequest req, HttpServletResponse res) {
        session.start(authService.changePassword(me, body, justJoined(req)), req, res);
    }

    private boolean justJoined(HttpServletRequest req) {
        return req.getSession().getAttribute(JOINED_AT) instanceof Long joinedAt
                && clock.millis() - joinedAt < JUST_JOINED.toMillis();
    }

    /** 링크 값이 서버 기록에 남지 않게 주소가 아니라 본문으로 받는다. */
    @PostMapping("/api/auth/invitation")
    InvitedView invited(@Valid @RequestBody AuthRequests.OpenInvitation body) {
        return authService.invited(body.token());
    }

    @PostMapping("/api/auth/unlock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unlock(@CurrentMember Member me, @Valid @RequestBody AuthRequests.Unlock body, HttpServletRequest req) {
        checkPin(me, body.pin(), req);
    }

    void checkPin(Member me, String pin, HttpServletRequest req) {
        HttpSession session = req.getSession();
        try {
            authService.unlock(me, pin, pinLock.failures(session));
        } catch (DomainException e) {
            pinLock.addFailure(session);
            throw e;
        }
        pinLock.open(session);
    }

    record WayBackView(boolean hasPassword) {
    }

    /** 번호를 잊었을 때 아이디로 다시 들어올 수 있는 사람인지. 아이디가 없는 사람은 로그아웃하면 혼자 돌아올 수 없다. */
    @GetMapping("/api/auth/way-back")
    WayBackView wayBack(@CurrentMember Member me) {
        return new WayBackView(authService.hasPassword(me));
    }

    @PostMapping("/api/auth/login")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void login(@Valid @RequestBody AuthRequests.Login body, HttpServletRequest req, HttpServletResponse res) {
        session.start(authService.login(body), req, res);
    }

    @PostMapping("/api/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(HttpServletRequest req) {
        session.end(req);
    }

    @PostMapping("/api/members/{id}/invitation")
    InvitationView invite(@CurrentMember Member me, @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean replace) {
        return invitationService.issue(me, id, replace);
    }

    /** 아이디 중복도 미리 조회하지 않고 유니크 제약의 판단을 따른다. */
    private static LoginMember uniqueLoginId(Supplier<LoginMember> signUp) {
        try {
            return signUp.get();
        } catch (DataIntegrityViolationException e) {
            throw new DomainException(Kind.CONFLICT, "이미 쓰고 있는 아이디예요.");
        }
    }
}
