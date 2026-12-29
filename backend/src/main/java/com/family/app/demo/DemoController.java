package com.family.app.demo;

import java.util.List;

import com.family.app.auth.LoginSession;
import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.CurrentMember;
import com.family.app.member.LoginMember;
import com.family.app.member.Member;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** 비밀번호 없이 나만의 예시 가족을 둘러본다. demo 프로필에만 있다. */
@RestController
@Profile("demo")
@RequestMapping("/api/demo")
class DemoController {

    record DemoMember(Long id, String name) {
    }

    private final DemoFamilies families;
    private final LoginSession session;

    DemoController(DemoFamilies families, LoginSession session) {
        this.families = families;
        this.session = session;
    }

    @PostMapping("/families")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void create(HttpServletRequest req, HttpServletResponse res) {
        enter(families.create(), req, res);
    }

    @GetMapping("/members")
    List<DemoMember> members(@CurrentMember Member me) {
        return families.switchable(me).stream().map(m -> new DemoMember(m.getId(), m.getName())).toList();
    }

    @PostMapping("/login/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void login(@CurrentMember Member me, @PathVariable Long memberId, HttpServletRequest req, HttpServletResponse res) {
        enter(families.switchable(me).stream().filter(m -> m.getId().equals(memberId)).findFirst()
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "예시 가족을 찾을 수 없어요.")), req, res);
    }

    private void enter(Member member, HttpServletRequest req, HttpServletResponse res) {
        session.start(new LoginMember(member.getId(), member.getLoginVersion(), false), req, res);
    }
}
