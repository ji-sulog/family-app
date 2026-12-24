package com.family.app.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class InvitationService {

    record InvitationView(String code, Instant expiresAt) {
    }

    private static final Duration VALID = Duration.ofDays(3);

    private final InvitationRepository invitations;
    private final MemberRepository members;
    private final Clock clock;

    InvitationService(InvitationRepository invitations, MemberRepository members, Clock clock) {
        this.invitations = invitations;
        this.members = members;
        this.clock = clock;
    }

    /** 코드 원문은 여기서 한 번만 알려준다. 잊으면 새로 만든다. */
    @Transactional
    InvitationView issue(Member me, Long memberId) {
        me.requireParent("초대는 부모만 할 수 있어요.");
        Member invited = members.findById(memberId).filter(m -> m.isSameFamily(me))
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "우리 가족을 찾을 수 없어요."));
        if (invited.hasJoined()) {
            throw new DomainException(Kind.CONFLICT, "이미 가입한 가족이에요.");
        }
        String code = InvitationCode.create();
        Instant expiresAt = clock.instant().plus(VALID);
        invitations.issue(memberId, InvitationCode.hash(code), expiresAt);
        return new InvitationView(code, expiresAt);
    }
}
