package com.family.app.allowance;

import com.family.app.member.DepartureListener;

import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 나간 사람의 용돈은 그 달의 가족 지출이므로 남긴다. */
@Component
@Order(1) // 용돈 기록이 요청을 가리키므로 요청보다 먼저 지운다
class AllowanceDeparture implements DepartureListener {

    private final JdbcClient jdbc;

    AllowanceDeparture(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void onFamilyDelete(Long familyId) {
        jdbc.sql("DELETE FROM allowance_entry WHERE member_id IN (SELECT id FROM member WHERE family_id = ?)").param(familyId).update();
    }
}
