package com.family.app.spending;

import com.family.app.member.DepartureListener;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class SpendingDeparture implements DepartureListener {

    private final JdbcClient jdbc;

    SpendingDeparture(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void onFamilyDelete(Long familyId) {
        jdbc.sql("DELETE FROM spending_change WHERE family_id = ?").param(familyId).update();
        jdbc.sql("DELETE FROM family_expense WHERE family_id = ?").param(familyId).update();
    }
}
