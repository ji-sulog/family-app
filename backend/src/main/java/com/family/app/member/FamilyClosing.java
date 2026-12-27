package com.family.app.member;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** 가구 탈퇴. 정해지면 바로 지우지 않고 7일 뒤에 지운다. 그 사이에는 살림지기 누구나 취소할 수 있다. */
@Service
public class FamilyClosing {

    static final Duration GRACE = Duration.ofDays(7);
    /** 링크로 들어온 살림지기가 탈퇴를 정하거나, 살림지기가 나간 뒤 남은 사람이 탈퇴를 정하려면 지나야 하는 시간 */
    public static final Duration TRUST_AFTER = Duration.ofDays(7);
    private static final Logger log = LoggerFactory.getLogger(FamilyClosing.class);

    private final JdbcClient jdbc;
    private final MemberRepository members;
    private final List<DepartureListener> listeners;
    private final TransactionTemplate tx;
    private final Clock clock;

    FamilyClosing(JdbcClient jdbc, MemberRepository members, List<DepartureListener> listeners, TransactionTemplate tx, Clock clock) {
        this.jdbc = jdbc;
        this.members = members;
        this.listeners = listeners;
        this.tx = tx;
        this.clock = clock;
    }

    /**
     * 나 말고 결정할 살림지기. 아직 들어오지 않은 사람은 승인할 수 없으므로 뺀다.
     * 방금 나간 살림지기가 있으면 기다리게 한다. 다른 살림지기의 새 링크로 들어가 대신 나가면 승인할 사람이 없어지기 때문이다.
     */
    public List<Member> otherKeepers(Member me) {
        List<Member> keepers = members.findByFamilyIdAndRoleOrderById(me.getFamilyId(), Role.KEEPER);
        if (keepers.stream().anyMatch(m -> m.hasLeftAfter(clock.instant().minus(TRUST_AFTER)))) {
            throw new DomainException(Kind.CONFLICT, "살림지기가 나간 지 %d일이 지나야 우리 집 탈퇴를 정할 수 있어요.".formatted(TRUST_AFTER.toDays()));
        }
        return keepers.stream()
                .filter(m -> m.hasJoined() && !m.getId().equals(me.getId())).toList();
    }

    public Optional<Instant> closesAt(Long familyId) {
        return jdbc.sql("SELECT closes_at FROM family_closing WHERE family_id = ?").param(familyId)
                .query((rs, n) -> rs.getTimestamp(1).toInstant()).optional();
    }

    /** 이미 정해져 있으면 날짜를 미루지 않는다. */
    @Transactional
    public void schedule(Long familyId) {
        jdbc.sql("INSERT INTO family_closing (family_id, closes_at) VALUES (?, ?) ON CONFLICT DO NOTHING")
                .params(familyId, clock.instant().plus(GRACE).atOffset(ZoneOffset.UTC)).update();
    }

    /** 살림지기가 나뿐이면 승인할 사람이 없으므로 바로 정한다. 둘 이상이면 요청을 올려 모두에게 승인받아야 한다. */
    @Transactional
    public void scheduleAlone(Member me) {
        me.requireKeeper("우리 집 탈퇴는 살림지기만 할 수 있어요.");
        if (!otherKeepers(me).isEmpty()) {
            throw new DomainException(Kind.CONFLICT, "다른 살림지기가 있어요. 탈퇴 요청을 올려 함께 정해주세요.");
        }
        schedule(me.getFamilyId());
    }

    @Transactional
    public void cancel(Member me) {
        me.requireKeeper("탈퇴 취소는 살림지기만 할 수 있어요.");
        jdbc.sql("DELETE FROM family_closing WHERE family_id = ?").param(me.getFamilyId()).update();
    }

    /** 한 집이 실패해도 다음 집을 지우고, 실패한 집은 다음 번에 다시 한다. */
    @Scheduled(fixedDelay = 3_600_000, initialDelay = 60_000)
    void deleteDue() {
        for (Long familyId : jdbc.sql("SELECT family_id FROM family_closing WHERE closes_at <= ?")
                .param(clock.instant().atOffset(ZoneOffset.UTC)).query(Long.class).list()) {
            try {
                tx.executeWithoutResult(s -> delete(familyId));
            } catch (RuntimeException e) {
                log.error("탈퇴한 가족을 지우지 못했다: {}", familyId, e);
            }
        }
    }

    private void delete(Long familyId) {
        // 기다리는 사이 취소됐거나 다른 서버가 먼저 지웠으면 그만둔다
        if (jdbc.sql("SELECT 1 FROM family_closing WHERE family_id = ? AND closes_at <= ? FOR UPDATE")
                .params(familyId, clock.instant().atOffset(ZoneOffset.UTC)).query(Integer.class).optional().isEmpty()) {
            return;
        }
        // 지우는 동안 새 기록이 끼어들지 못하게 한다. 이 행을 가리키는 INSERT는 외래 키를 확인하느라 여기서 기다리다 실패한다
        jdbc.sql("SELECT id FROM family WHERE id = ? FOR UPDATE").param(familyId).query(Long.class).list();
        jdbc.sql("SELECT id FROM member WHERE family_id = ? ORDER BY id FOR UPDATE").param(familyId).query(Long.class).list();
        listeners.forEach(l -> l.onFamilyDelete(familyId));
        // 어느 모듈이 빠뜨린 표가 있으면 외래 키에 걸려 모두 되돌아간다. 일부만 지워진 집은 생기지 않는다
        jdbc.sql("DELETE FROM member WHERE family_id = ?").param(familyId).update();
        jdbc.sql("DELETE FROM family_closing WHERE family_id = ?").param(familyId).update();
        jdbc.sql("DELETE FROM family WHERE id = ?").param(familyId).update();
        log.info("탈퇴한 가족을 지웠다: {}", familyId);
    }
}
