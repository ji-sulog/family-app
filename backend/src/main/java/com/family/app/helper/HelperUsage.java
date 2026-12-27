package com.family.app.helper;

import java.time.Clock;
import java.time.LocalDate;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.DepartureListener;
import com.family.app.member.Member;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 하루에 AI의 답을 받은 횟수. 읽고 나서 더하면 동시에 물을 때 넘으므로, 한 문장으로 확인하면서 더한다. */
@Component
class HelperUsage implements DepartureListener {

    private final JdbcClient jdbc;
    private final Clock clock;
    private final int perMember;
    private final int total;

    HelperUsage(JdbcClient jdbc, Clock clock, @Value("${app.helper.daily-per-member}") int perMember,
            @Value("${app.helper.daily-total}") int total) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.perMember = perMember;
        this.total = total;
    }

    /** 서비스 전체의 횟수를 넘으면 내 횟수를 올린 것도 되돌아간다. */
    @Transactional
    void take(Member me) {
        if (!add(me.getId(), perMember)) {
            throw new DomainException(Kind.TOO_MANY, "오늘은 AI의 답을 " + perMember + "번 다 받았어요. 내일 다시 해봐 주세요.");
        }
        if (!add(null, total)) {
            throw new DomainException(Kind.TOO_MANY, "오늘은 AI가 답을 많이 써서 쉬고 있어요. 내일 다시 해봐 주세요.");
        }
    }

    private boolean add(Long memberId, int limit) {
        return jdbc.sql("""
                INSERT INTO helper_usage (member_id, day, count) VALUES (:member, :day, 1)
                ON CONFLICT (member_id, day) DO UPDATE SET count = helper_usage.count + 1 WHERE helper_usage.count < :limit
                """).param("member", memberId, java.sql.Types.BIGINT).param("day", LocalDate.now(clock)).param("limit", limit).update() == 1;
    }

    @Override
    public void onLeave(Member member) {
        jdbc.sql("DELETE FROM helper_usage WHERE member_id = ?").param(member.getId()).update();
    }

    @Override
    public void onFamilyDelete(Long familyId) {
        jdbc.sql("DELETE FROM helper_usage WHERE member_id IN (SELECT id FROM member WHERE family_id = ?)").param(familyId).update();
    }
}
