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

    record InvitationView(String token, Instant expiresAt) {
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

    /**
     * 링크 값은 여기서 한 번만 알려준다. 이미 들어온 사람에게 다시 만들면 그 사람이 쓰던 기기는 모두 로그아웃된다.
     * 링크를 먼저 바꾸고 로그인을 끊는다. 순서가 반대면 그 사이에 옛 링크로 들어온 로그인이 살아남는다.
     */
    @Transactional
    InvitationView issue(Member me, Long memberId) {
        me.requireParent("초대는 부모만 할 수 있어요.");
        members.findById(memberId).filter(m -> m.isSameFamily(me))
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "우리 가족을 찾을 수 없어요."));
        if (memberId.equals(me.getId())) {
            throw new DomainException(Kind.INVALID, "내 링크는 다른 부모만 만들 수 있어요.");
        }
        String token = InvitationToken.create();
        Instant expiresAt = clock.instant().plus(VALID);
        invitations.issue(memberId, InvitationToken.hash(token), expiresAt);
        members.endLogins(memberId);
        return new InvitationView(token, expiresAt);
    }
}
