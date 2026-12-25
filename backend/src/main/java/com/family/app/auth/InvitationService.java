package com.family.app.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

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
     * 링크 값은 여기서 한 번만 알려준다. 이미 들어온 사람에게 다시 만들면 그 사람이 쓰던 기기는 모두 로그아웃되고,
     * 그 사람이 만들어 둔 링크도 못 쓰게 된다. 남겨두면 그 링크로 다른 사람이 되어 다시 들어올 수 있다.
     */
    @Transactional
    InvitationView issue(Member me, Long memberId) {
        me.requireParent("초대는 부모만 할 수 있어요.");
        // 두 사람의 행을 늘 같은 순서로 잠근다. 부모 둘이 서로를 동시에 로그아웃시켜도 교착이 생기지 않는다
        Map<Long, Member> locked = members.findAllByIdForUpdate(List.of(me.getId(), memberId)).stream()
                .collect(Collectors.toMap(Member::getId, Function.identity()));
        // 기다리는 사이에 내가 먼저 로그아웃됐으면 링크를 만들 수 없다
        if (locked.get(me.getId()).getLoginVersion() != me.getLoginVersion()) {
            throw new DomainException(Kind.UNAUTHENTICATED, "다시 로그인해주세요.");
        }
        if (!locked.containsKey(memberId) || !locked.get(memberId).isSameFamily(me)) {
            throw new DomainException(Kind.NOT_FOUND, "우리 가족을 찾을 수 없어요.");
        }
        if (memberId.equals(me.getId())) {
            throw new DomainException(Kind.INVALID, "내 링크는 다른 부모만 만들 수 있어요.");
        }
        String token = InvitationToken.create();
        Instant expiresAt = clock.instant().plus(VALID);
        invitations.issue(memberId, InvitationToken.hash(token), expiresAt, me.getId());
        invitations.deleteIssuedBy(memberId);
        members.endLogins(memberId);
        return new InvitationView(token, expiresAt);
    }
}
