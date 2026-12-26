package com.family.app.member;

import java.time.Clock;
import java.util.List;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 혼자 나가기. 가족과 함께 만든 기록은 남기고 내가 누구인지는 지운다. */
@Service
public class MemberDeparture {

    private final FamilyRepository families;
    private final MemberRepository members;
    private final List<DepartureListener> listeners;
    private final Clock clock;

    MemberDeparture(FamilyRepository families, MemberRepository members, List<DepartureListener> listeners, Clock clock) {
        this.families = families;
        this.members = members;
        this.listeners = listeners;
        this.clock = clock;
    }

    /** 가족을 먼저 잠근다. 살림지기 둘이 동시에 나가서 아무도 남지 않거나, 나가는 사람이 새 요청의 결정자가 되지 않게 한다. */
    @Transactional
    public void leave(Member me) {
        families.findByIdForUpdate(me.getFamilyId());
        List<Member> others = members.findByFamilyIdAndLeftAtIsNullOrderById(me.getFamilyId()).stream()
                .filter(m -> !m.getId().equals(me.getId())).toList();
        if (me.isKeeper() && others.stream().noneMatch(m -> m.isKeeper() && m.hasJoined())) {
            throw new DomainException(Kind.CONFLICT, "내가 마지막 살림지기라 혼자 나갈 수 없어요. 다른 살림지기를 먼저 초대하거나, 우리 집 탈퇴를 해주세요.");
        }
        listeners.forEach(l -> l.onLeave(me));
        members.findByIdForUpdate(me.getId()).filter(m -> !m.hasLeft())
                .orElseThrow(() -> new DomainException(Kind.UNAUTHENTICATED, "다시 로그인해주세요."))
                .leave(clock.instant());
    }
}
