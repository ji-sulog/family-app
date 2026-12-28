package com.family.app.letter;

import java.time.Clock;
import java.time.ZoneOffset;

import com.family.app.member.DepartureListener;
import com.family.app.member.Member;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 나간 사람이 보낸 편지는 받은 사람의 것이므로 남긴다. 아직 도착하지 않은 편지와 나에게 쓴 편지는 받은 가족이 없으므로 지운다. */
@Component
class LetterDeparture implements DepartureListener {

    private final JdbcClient jdbc;
    private final Clock clock;

    LetterDeparture(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public void onLeave(Member member) {
        jdbc.sql("""
                WITH mine AS (
                  SELECT l.id FROM letter l WHERE l.sender_id = :me AND (l.arrives_at > :now
                    OR EXISTS (SELECT 1 FROM letter_recipient r WHERE r.letter_id = l.id AND r.member_id = :me))
                ), gone AS (DELETE FROM letter_recipient WHERE letter_id IN (SELECT id FROM mine))
                DELETE FROM letter WHERE id IN (SELECT id FROM mine)
                """).param("me", member.getId()).param("now", clock.instant().atOffset(ZoneOffset.UTC)).update();
    }

    @Override
    public void onFamilyDelete(Long familyId) {
        jdbc.sql("DELETE FROM letter_recipient WHERE member_id IN (SELECT id FROM member WHERE family_id = ?)").param(familyId).update();
        jdbc.sql("DELETE FROM letter WHERE sender_id IN (SELECT id FROM member WHERE family_id = ?)").param(familyId).update();
    }
}
