package com.family.app.bulletin;

import java.time.Clock;
import java.time.LocalDate;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;
import com.family.app.push.Notice;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 바꾸는 일만 맡는다. 제약 위반으로 롤백돼도 호출한 쪽(BulletinService)은 이어서 조회할 수 있다. */
@Component
class BulletinWriter {

    /** 너무 많이 붙으면 아무도 읽지 않는다. */
    static final int MAX_SHOWN = 20;

    private final BulletinRepository bulletins;
    private final BulletinChecks checks;
    private final MemberRepository members;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    BulletinWriter(BulletinRepository bulletins, BulletinChecks checks, MemberRepository members, ApplicationEventPublisher events, Clock clock) {
        this.bulletins = bulletins;
        this.checks = checks;
        this.members = members;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    Bulletin save(Member author, BulletinPost cmd) {
        LocalDate today = LocalDate.now(clock);
        Bulletin bulletin = bulletins.saveAndFlush(new Bulletin(author, cmd.body(), cmd.showUntil(), cmd.idempotencyKey(), today, clock.instant()));
        if (bulletins.countByFamilyIdAndShowUntilGreaterThanEqual(author.getFamilyId(), today) > MAX_SHOWN) {
            throw new DomainException(Kind.CONFLICT, "붙어 있는 공지가 " + MAX_SHOWN + "개예요. 지난 것을 내리고 올려주세요.");
        }
        events.publishEvent(new Notice(members.findByFamilyIdAndLeftAtIsNullOrderById(author.getFamilyId()).stream()
                .map(Member::getId).filter(id -> !id.equals(author.getId())).toList(), author.getName() + ": 공지를 올렸어요", "/bulletins"));
        return bulletin;
    }

    /** 다시 눌러도 처음 확인한 때가 남는다. */
    @Transactional
    void check(Member me, Long id) {
        if (!visible(me, id).isWrittenBy(me)) {
            checks.add(id, me.getId(), clock.instant());
        }
    }

    @Transactional
    void remove(Member me, Long id) {
        if (!visible(me, id).isRemovableBy(me)) {
            throw new DomainException(Kind.FORBIDDEN, "올린 사람과 살림지기만 내릴 수 있어요.");
        }
        bulletins.remove(id);
    }

    private Bulletin visible(Member me, Long id) {
        return bulletins.findById(id).filter(b -> b.isVisibleTo(me))
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "공지를 찾을 수 없어요. 내려갔을 수 있어요."));
    }
}
