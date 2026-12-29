package com.family.app.demo;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 둘러보는 사람마다 하나씩 만드는 예시 가족. 무엇이 들어 있는지는 db/demo에 있다. */
@Component
@Profile("demo")
class DemoFamilies {

    private static final Duration KEEP = Duration.ofDays(1);
    /** 누가 마구 눌러도 디스크가 차지 않게 한다. 동시에 누르면 몇 개 넘을 수 있지만 괜찮다. */
    static final int MOST = 500;

    private final JdbcClient jdbc;
    private final MemberRepository members;
    private final Clock clock;

    DemoFamilies(JdbcClient jdbc, MemberRepository members, Clock clock) {
        this.jdbc = jdbc;
        this.members = members;
        this.clock = clock;
    }

    /** @return 새 가족의 엄마 */
    Member create() {
        if (jdbc.sql("SELECT count(*) FROM demo_family").query(Integer.class).single() >= MOST) {
            throw new DomainException(Kind.TOO_MANY, "지금은 둘러보는 사람이 많아요. 잠시 뒤 다시 눌러주세요.");
        }
        Long mom = jdbc.sql("SELECT create_demo_family(?)").param(OffsetDateTime.now(clock)).query(Long.class).single();
        return members.findById(mom).orElseThrow();
    }

    /** 바꿔볼 수 있는 사람들. 이 서버에서 직접 가입한 가족은 비어 있다. 비밀번호 없이 서로 들어가면 안 된다. */
    List<Member> switchable(Member me) {
        if (jdbc.sql("SELECT 1 FROM demo_family WHERE family_id = ?").param(me.getFamilyId()).query(Integer.class).optional().isEmpty()) {
            return List.of();
        }
        return members.findByFamilyIdAndLeftAtIsNullOrderById(me.getFamilyId()).stream().filter(Member::hasJoined).toList();
    }

    /** 하루가 지나면 탈퇴한 집으로 넘긴다. 지우는 일은 FamilyClosing이 이미 할 줄 안다. */
    @Scheduled(fixedDelay = 3_600_000)
    void expire() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        jdbc.sql("""
                INSERT INTO family_closing (family_id, closes_at) SELECT family_id, :now FROM demo_family WHERE created_at <= :old
                ON CONFLICT (family_id) DO UPDATE SET closes_at = excluded.closes_at
                """).param("now", now).param("old", now.minus(KEEP)).update();
    }
}
