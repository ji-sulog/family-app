package com.family.app.auth;

import java.time.Instant;

import com.family.app.member.CurrentMember;
import com.family.app.member.FamilyClosing;
import com.family.app.member.Member;
import com.family.app.member.MemberDeparture;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/** 나가기와 가구 탈퇴. 켜둔 폰을 집어든 다른 사람이 누르지 못하게 숫자 4자리를 한 번 더 묻는다. */
@RestController
class DepartureController {

    /** @param closesAt 우리 집 기록을 지우는 때. 탈퇴하기로 하지 않았으면 null */
    record ClosingView(Instant closesAt) {
    }

    private final MemberDeparture departure;
    private final FamilyClosing closing;
    private final AuthController auth;
    private final LoginSession session;

    DepartureController(MemberDeparture departure, FamilyClosing closing, AuthController auth, LoginSession session) {
        this.departure = departure;
        this.closing = closing;
        this.auth = auth;
        this.session = session;
    }

    @PostMapping("/api/me/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void leave(@CurrentMember Member me, @Valid @RequestBody AuthRequests.Unlock body, HttpServletRequest req) {
        auth.checkPin(me, body.pin(), req);
        departure.leave(me);
        session.end(req);
    }

    @GetMapping("/api/family/closing")
    ClosingView closing(@CurrentMember Member me) {
        return new ClosingView(closing.closesAt(me.getFamilyId()).orElse(null));
    }

    @PostMapping("/api/family/closing")
    ClosingView closeAlone(@CurrentMember Member me, @Valid @RequestBody AuthRequests.Unlock body, HttpServletRequest req) {
        auth.checkPin(me, body.pin(), req);
        closing.scheduleAlone(me);
        return closing(me);
    }

    @DeleteMapping("/api/family/closing")
    ClosingView cancelClosing(@CurrentMember Member me) {
        closing.cancel(me);
        return closing(me);
    }
}
