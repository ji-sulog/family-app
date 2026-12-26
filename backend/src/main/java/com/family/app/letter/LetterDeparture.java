package com.family.app.letter;

import com.family.app.member.DepartureListener;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 나간 사람이 보낸 편지는 받은 사람의 것이므로 남긴다. */
@Component
class LetterDeparture implements DepartureListener {

    private final JdbcClient jdbc;

    LetterDeparture(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void onFamilyDelete(Long familyId) {
        jdbc.sql("DELETE FROM letter_recipient WHERE member_id IN (SELECT id FROM member WHERE family_id = ?)").param(familyId).update();
        jdbc.sql("DELETE FROM letter WHERE sender_id IN (SELECT id FROM member WHERE family_id = ?)").param(familyId).update();
    }
}
