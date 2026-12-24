package com.family.app.member;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class MemberService {

    /** 공개 범위는 부모에게만 알려준다. 그 밖에는 null이다. */
    record MemberView(Long id, String name, Role role, Visibility visibility, Visibility recommendedVisibility) {
    }

    private final MemberRepository members;
    private final Clock clock;

    MemberService(MemberRepository members, Clock clock) {
        this.members = members;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    List<MemberView> family(Member me) {
        int year = LocalDate.now(clock).getYear();
        return members.findByFamilyIdOrderById(me.getFamilyId()).stream()
                .map(m -> me.isParent() && !m.isParent()
                        ? new MemberView(m.getId(), m.getName(), m.getRole(), m.getVisibility(),
                                Visibility.recommendedFor(m.getBirthDate(), year))
                        : new MemberView(m.getId(), m.getName(), m.getRole(), null, null))
                .toList();
    }

    @Transactional
    void changeVisibility(Member me, Long childId, Visibility visibility) {
        if (!me.isParent()) {
            throw new DomainException(Kind.FORBIDDEN, "공개 범위는 부모만 정할 수 있어요.");
        }
        members.findById(childId)
                .filter(m -> m.getFamilyId().equals(me.getFamilyId()) && !m.isParent())
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "우리 집 자녀를 찾을 수 없어요."))
                .changeVisibility(visibility);
    }
}
