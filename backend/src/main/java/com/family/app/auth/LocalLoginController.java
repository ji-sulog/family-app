package com.family.app.auth;

import java.util.List;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.LoginMember;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;
import com.family.app.member.Role;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** 예시 가족으로 비밀번호 없이 들어간다. local 프로필에만 있다. */
@RestController
@Profile("local")
class LocalLoginController {

    static final long SAMPLE_FAMILY = 1;

    record SampleMember(Long id, String name, Role role) {
    }

    private final MemberRepository members;
    private final LoginSession session;

    LocalLoginController(MemberRepository members, LoginSession session) {
        this.members = members;
        this.session = session;
    }

    @GetMapping("/api/local/members")
    List<SampleMember> members() {
        return members.findByFamilyIdAndLeftAtIsNullOrderById(SAMPLE_FAMILY).stream().filter(m -> m.hasJoined())
                .map(m -> new SampleMember(m.getId(), m.getName(), m.getRole())).toList();
    }

    @PostMapping("/api/local/login/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void login(@PathVariable Long memberId, HttpServletRequest req, HttpServletResponse res) {
        Member member = members.findById(memberId).filter(m -> m.getFamilyId() == SAMPLE_FAMILY)
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "예시 가족을 찾을 수 없어요."));
        session.start(new LoginMember(memberId, member.getLoginVersion(), false), req, res);
    }
}
