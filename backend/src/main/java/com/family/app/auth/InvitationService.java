package com.family.app.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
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
public class InvitationService {

    public record InvitationView(String token, Instant expiresAt) {
    }

    private static final Duration VALID = Duration.ofDays(3);
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("M월 d일 H:mm");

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
     *
     * @param replace 아직 쓸 수 있는 링크가 있어도 새로 만든다. false면 누가 만든 링크가 있는지 알려주고 멈춘다.
     */
    @Transactional
    InvitationView issue(Member me, Long memberId, boolean replace) {
        me.requireKeeper("초대는 살림지기만 할 수 있어요.");
        // 두 사람의 행을 늘 같은 순서로 잠근다. 살림지기 둘이 서로를 동시에 로그아웃시켜도 교착이 생기지 않는다
        Map<Long, Member> locked = members.findAllByIdForUpdate(List.of(me.getId(), memberId)).stream()
                .collect(Collectors.toMap(Member::getId, Function.identity()));
        // 기다리는 사이에 내가 먼저 로그아웃됐으면 링크를 만들 수 없다
        if (locked.get(me.getId()).getLoginVersion() != me.getLoginVersion()) {
            throw new DomainException(Kind.UNAUTHENTICATED, "다시 로그인해주세요.");
        }
        if (!locked.containsKey(memberId) || !locked.get(memberId).isSameFamily(me) || locked.get(memberId).hasLeft()) {
            throw new DomainException(Kind.NOT_FOUND, "우리 가족을 찾을 수 없어요.");
        }
        if (memberId.equals(me.getId())) {
            throw new DomainException(Kind.INVALID, "내 링크는 다른 살림지기만 만들 수 있어요.");
        }
        return create(memberId, me.getId(), replace);
    }

    /** 가족이 아닌 운영자가 만든다. 만든 사람은 비워둔다. member는 부르는 쪽이 이미 잠가둔 사람이다. */
    @Transactional
    public InvitationView issue(Member member, boolean replace) {
        return create(member.getId(), null, replace);
    }

    /** 모든 기기에서 로그아웃시킨다. 그 사람이 만들어 둔 링크도 버린다. */
    @Transactional
    public void endLogins(Long memberId) {
        invitations.deleteIssuedBy(memberId);
        members.endLogins(memberId);
    }

    private InvitationView create(Long memberId, Long issuedBy, boolean replace) {
        if (!replace) {
            // 사람을 잠근 뒤에 보므로, 두 살림지기가 동시에 만들어도 뒤에 온 쪽은 앞의 링크를 알게 된다
            invitations.findById(memberId).filter(i -> !i.isExpired(clock.instant())).ifPresent(this::refuse);
        }
        String token = InvitationToken.create();
        Instant expiresAt = clock.instant().plus(VALID);
        invitations.issue(memberId, InvitationToken.hash(token), expiresAt, issuedBy);
        invitations.deleteIssuedBy(memberId);
        members.endLogins(memberId);
        return new InvitationView(token, expiresAt);
    }

    private void refuse(Invitation alive) {
        // 만든 사람이 비어 있으면(운영자가 만들었으면) 언제 만들었는지만 알려준다
        String issuer = alive.getIssuedBy() == null ? "" : members.findById(alive.getIssuedBy()).orElseThrow().getName() + " · ";
        String when = WHEN.format(alive.getExpiresAt().minus(VALID).atZone(clock.getZone()));
        throw new DomainException(Kind.CONFLICT, "아직 쓰지 않은 링크가 있어요. (%s%s에 만듦) 새로 만들면 그 링크는 못 쓰게 돼요."
                .formatted(issuer, when));
    }
}
