package com.family.app.auth;

import java.util.function.Supplier;

import com.family.app.auth.InvitationService.InvitationView;
import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.CurrentMember;
import com.family.app.member.Member;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
class AuthController {

    private final AuthService authService;
    private final InvitationService invitationService;
    private final LoginSession session;

    AuthController(AuthService authService, InvitationService invitationService, LoginSession session) {
        this.authService = authService;
        this.invitationService = invitationService;
        this.session = session;
    }

    @PostMapping("/api/auth/families")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void createFamily(@Valid @RequestBody AuthRequests.CreateFamily body, HttpServletRequest req, HttpServletResponse res) {
        session.start(uniqueLoginId(() -> authService.createFamily(body)), req, res);
    }

    @PostMapping("/api/auth/join")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void join(@Valid @RequestBody AuthRequests.Join body, HttpServletRequest req, HttpServletResponse res) {
        session.start(uniqueLoginId(() -> authService.join(body)), req, res);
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
    InvitationView invite(@CurrentMember Member me, @PathVariable Long id) {
        return invitationService.issue(me, id);
    }

    /** 아이디 중복도 미리 조회하지 않고 유니크 제약의 판단을 따른다. */
    private static Long uniqueLoginId(Supplier<Long> signUp) {
        try {
            return signUp.get();
        } catch (DataIntegrityViolationException e) {
            throw new DomainException(Kind.CONFLICT, "이미 쓰고 있는 아이디예요.");
        }
    }
}
