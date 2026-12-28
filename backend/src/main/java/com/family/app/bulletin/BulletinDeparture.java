package com.family.app.bulletin;

import com.family.app.member.DepartureListener;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 나간 사람이 올린 공지는 가족 모두의 것이므로 남긴다. */
@Component
class BulletinDeparture implements DepartureListener {

    private final JdbcClient jdbc;

    BulletinDeparture(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void onFamilyDelete(Long familyId) {
        jdbc.sql("DELETE FROM bulletin WHERE family_id = ?").param(familyId).update();
    }
}
