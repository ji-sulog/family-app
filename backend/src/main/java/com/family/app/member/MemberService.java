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
public class MemberService {

    /** 들어온 때와 구성원의 공개 범위는 살림지기에게만 알려준다. 그 밖에는 null이다. */
    public record MemberView(Long id, String name, Role role, boolean joined, Instant joinedAt,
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
        List<MemberView> all = views(me.getFamilyId());
        return me.isKeeper() ? all : all.stream()
                .map(m -> new MemberView(m.id(), m.name(), m.role(), m.joined(), null, null, null)).toList();
    }

    /** 살림지기가 보는 것과 같은 한 집의 구성원. 누가 보는지는 부르는 쪽이 확인한다. */
    @Transactional(readOnly = true)
    public List<MemberView> everyone(Long familyId) {
        return views(familyId);
    }

    private List<MemberView> views(Long familyId) {
        int year = LocalDate.now(clock).getYear();
        return members.findByFamilyIdAndLeftAtIsNullOrderById(familyId).stream()
                .map(m -> new MemberView(m.getId(), m.getName(), m.getRole(), m.hasJoined(), m.getJoinedAt(), m.getVisibility(),
                        m.isKeeper() ? null : Visibility.recommendedFor(m.getBirthDate(), year)))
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
        me.requireKeeper("가족은 살림지기만 등록할 수 있어요.");
        // shortcut: 동시에 등록하면 같은 이름이 둘 생길 수 있다. 헷갈릴 뿐 틀린 데이터는 아니라 유니크 제약은 두지 않는다
        if (members.existsByFamilyIdAndName(me.getFamilyId(), cmd.name().strip())) {
            throw sameName();
        }
        if (cmd.role() == Role.KEEPER) {
            members.save(Member.keeper(me.getFamilyId(), cmd.name().strip()));
            return;
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate birthDate = cmd.birthDate();
        if (birthDate == null || birthDate.isAfter(today) || birthDate.isBefore(today.minusYears(100))) {
            throw new DomainException(Kind.INVALID, "구성원의 생년월일을 확인해주세요.");
        }
        members.save(Member.member(me.getFamilyId(), cmd.name().strip(), birthDate,
                Visibility.recommendedFor(birthDate, today.getYear())));
    }

    /** member는 부르는 쪽이 이미 잠가둔 사람이다. */
    @Transactional
    public void rename(Member member, String name) {
        if (members.existsByFamilyIdAndNameAndIdNot(member.getFamilyId(), name.strip(), member.getId())) {
            throw sameName();
        }
        member.rename(name.strip());
    }

    private static DomainException sameName() {
        return new DomainException(Kind.CONFLICT, "같은 이름이 이미 있어요. 구분할 수 있는 이름으로 적어주세요.");
    }

    @Transactional
    void remove(Member me, Long memberId) {
        me.requireKeeper("가족은 살림지기만 지울 수 있어요.");
        // 지우는 사이에 초대 링크로 들어올 수 있으므로 먼저 잠그고 본다
        delete(members.findByIdForUpdate(memberId).filter(m -> m.isSameFamily(me) && !m.hasLeft())
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "우리 가족을 찾을 수 없어요.")));
    }

    /** member는 부르는 쪽이 이미 잠가둔 사람이다. */
    @Transactional
    public void remove(Member member) {
        delete(member);
    }

    /** 잘못 등록한 사람만 지운다. 가입했거나 기록이 있으면 지울 수 없다. */
    private void delete(Member member) {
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
    void changeVisibility(Member me, Long memberId, Visibility visibility) {
        me.requireKeeper("공개 범위는 살림지기만 정할 수 있어요.");
        members.findById(memberId)
                .filter(m -> m.isSameFamily(me) && !m.isKeeper() && !m.hasLeft())
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "우리 집 구성원을 찾을 수 없어요."))
                .changeVisibility(visibility);
    }
}
