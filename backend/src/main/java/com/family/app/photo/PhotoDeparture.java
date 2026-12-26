package com.family.app.photo;

import com.family.app.member.DepartureListener;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 나간 사람이 올린 사진은 가족 모두의 것이므로 남긴다. */
@Component
class PhotoDeparture implements DepartureListener {

    private final JdbcClient jdbc;

    PhotoDeparture(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void onFamilyDelete(Long familyId) {
        jdbc.sql("DELETE FROM photo WHERE family_id = ?").param(familyId).update();
    }
}
