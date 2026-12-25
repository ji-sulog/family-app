package com.family.app.member;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class MemberService {

    /** 들어온 때와 자녀의 공개 범위는 부모에게만 알려준다. 그 밖에는 null이다. */
    record MemberView(Long id, String name, Role role, boolean joined, Instant joinedAt,
            Visibility visibility, Visibility recommendedVisibility) {
    }

    record MeView(Long id, String name, Role role, String familyName, boolean hasPassword) {
    }

    private final MemberRepository members;
    private final FamilyRepository families;
    private final Clock clock;

    MemberService(MemberRepository members, FamilyRepository families, Clock clock) {
        this.members = members;
        this.families = families;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    List<MemberView> family(Member me) {
        int year = LocalDate.now(clock).getYear();
        return members.findByFamilyIdOrderById(me.getFamilyId()).stream()
                .map(m -> me.isParent() && !m.isParent()
                        ? new MemberView(m.getId(), m.getName(), m.getRole(), m.hasJoined(), m.getJoinedAt(), m.getVisibility(),
                                Visibility.recommendedFor(m.getBirthDate(), year))
                        : new MemberView(m.getId(), m.getName(), m.getRole(), m.hasJoined(),
                                me.isParent() ? m.getJoinedAt() : null, null, null))
                .toList();
    }

    @Transactional(readOnly = true)
    MeView me(Member me) {
        return new MeView(me.getId(), me.getName(), me.getRole(),
                families.findById(me.getFamilyId()).orElseThrow().getName(), members.hasPassword(me.getId()));
    }

    /** 결재 시스템에서 관리자가 기안자를 등록해주는 것과 같다. 들어오는 것은 초대 링크로 본인이 한다. */
    @Transactional
    void register(Member me, MemberRegister cmd) {
        me.requireParent("가족은 부모만 등록할 수 있어요.");
        // shortcut: 동시에 등록하면 같은 이름이 둘 생길 수 있다. 헷갈릴 뿐 틀린 데이터는 아니라 유니크 제약은 두지 않는다
        if (members.existsByFamilyIdAndName(me.getFamilyId(), cmd.name().strip())) {
            throw new DomainException(Kind.CONFLICT, "같은 이름이 이미 있어요. 구분할 수 있는 이름으로 적어주세요.");
        }
        if (cmd.role() == Role.PARENT) {
            members.save(Member.parent(me.getFamilyId(), cmd.name().strip()));
            return;
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate birthDate = cmd.birthDate();
        if (birthDate == null || birthDate.isAfter(today) || birthDate.isBefore(today.minusYears(100))) {
            throw new DomainException(Kind.INVALID, "자녀의 생년월일을 확인해주세요.");
        }
        members.save(Member.child(me.getFamilyId(), cmd.name().strip(), birthDate,
                Visibility.recommendedFor(birthDate, today.getYear())));
    }

    /** 잘못 등록한 사람을 지운다. 가입했거나 기록이 있으면 지울 수 없다. */
    @Transactional
    void remove(Member me, Long memberId) {
        me.requireParent("가족은 부모만 지울 수 있어요.");
        // 지우는 사이에 초대 링크로 들어올 수 있으므로 먼저 잠그고 본다
        Member member = members.findByIdForUpdate(memberId).filter(m -> m.isSameFamily(me))
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "우리 가족을 찾을 수 없어요."));
        if (member.hasJoined()) {
            throw new DomainException(Kind.CONFLICT, "이미 가입한 가족은 지울 수 없어요.");
        }
        try {
            members.delete(member);
            members.flush();
        } catch (DataIntegrityViolationException e) {
            throw new DomainException(Kind.CONFLICT, "요청이나 용돈 기록이 있어서 지울 수 없어요.");
        }
    }

    @Transactional
    void changeVisibility(Member me, Long childId, Visibility visibility) {
        me.requireParent("공개 범위는 부모만 정할 수 있어요.");
        members.findById(childId)
                .filter(m -> m.isSameFamily(me) && !m.isParent())
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "우리 집 자녀를 찾을 수 없어요."))
                .changeVisibility(visibility);
    }
}
