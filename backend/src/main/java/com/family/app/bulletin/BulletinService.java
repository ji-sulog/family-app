package com.family.app.bulletin;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

@Service
class BulletinService {

    record BulletinPage(List<BulletinView> bulletins, boolean hasMore) {
    }

    private static final int PAGE_SIZE = 30;

    private final BulletinWriter writer;
    private final BulletinRepository bulletins;
    private final BulletinChecks checks;
    private final MemberRepository members;
    private final Clock clock;

    BulletinService(BulletinWriter writer, BulletinRepository bulletins, BulletinChecks checks, MemberRepository members, Clock clock) {
        this.writer = writer;
        this.bulletins = bulletins;
        this.checks = checks;
        this.members = members;
        this.clock = clock;
    }

    /**
     * 같은 키가 이미 있으면 먼저 저장된 공지를 돌려준다.
     * 여기에 트랜잭션을 걸면 제약 위반 뒤 rollback-only가 되어 그 공지를 돌려줄 수 없다.
     */
    BulletinView submit(Member me, BulletinPost cmd) {
        try {
            return views(me, List.of(writer.save(me, cmd))).getFirst();
        } catch (DataIntegrityViolationException e) {
            Bulletin existing = bulletins.findByIdempotencyKey(cmd.idempotencyKey().toString()).orElseThrow(() -> e);
            if (!existing.isWrittenBy(me)) {
                throw new DomainException(Kind.CONFLICT, "공지 쓰기를 다시 열고 올려주세요.");
            }
            return views(me, List.of(existing)).getFirst();
        }
    }

    /** 지금 붙어 있는 공지. 내가 확인할 것이 먼저고, 그 안에서는 최근 것부터다. */
    List<BulletinView> now(Member me) {
        return views(me, bulletins.findByFamilyIdAndShowUntilGreaterThanEqualOrderByIdDesc(me.getFamilyId(), LocalDate.now(clock)))
                .stream().sorted(Comparator.comparing(b -> !b.myTurn())).toList();
    }

    /** 지난 것까지 모두. 최근 것부터 준다. */
    BulletinPage list(Member me, long before) {
        List<Bulletin> found = bulletins.findByFamilyIdAndIdLessThanOrderByIdDesc(me.getFamilyId(), before, Limit.of(PAGE_SIZE + 1));
        return new BulletinPage(views(me, found.stream().limit(PAGE_SIZE).toList()), found.size() > PAGE_SIZE);
    }

    private List<BulletinView> views(Member me, List<Bulletin> found) {
        Map<Long, Set<Long>> checked = checks.find(found.stream().map(Bulletin::getId).toList());
        List<Member> family = members.findByFamilyIdAndLeftAtIsNullOrderById(me.getFamilyId()).stream().filter(Member::hasJoined).toList();
        LocalDate today = LocalDate.now(clock);
        return found.stream().map(b -> BulletinView.of(b, checked.getOrDefault(b.getId(), Set.of()), family, me, today)).toList();
    }
}
