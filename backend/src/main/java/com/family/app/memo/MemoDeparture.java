package com.family.app.memo;

import com.family.app.member.DepartureListener;
import com.family.app.member.Member;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 편지나 사진과 달리 가족의 것이 아니므로 혼자 나갈 때도 지운다. */
@Component
class MemoDeparture implements DepartureListener {

    private final JdbcClient jdbc;

    MemoDeparture(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void onLeave(Member member) {
        jdbc.sql("DELETE FROM memo WHERE member_id = ?").param(member.getId()).update();
    }

    @Override
    public void onFamilyDelete(Long familyId) {
        jdbc.sql("DELETE FROM memo WHERE member_id IN (SELECT id FROM member WHERE family_id = ?)").param(familyId).update();
    }
}
