package com.family.app.auth;

import com.family.app.member.DepartureListener;
import com.family.app.member.Member;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 로그인에 쓰던 것을 지우고 모든 기기에서 내보낸다. */
@Component
class AccountDeparture implements DepartureListener {

    private final InvitationService invitations;
    private final JdbcClient jdbc;

    AccountDeparture(InvitationService invitations, JdbcClient jdbc) {
        this.invitations = invitations;
        this.jdbc = jdbc;
    }

    @Override
    public void onLeave(Member member) {
        invitations.endLogins(member.getId());
        for (String table : new String[] {"account", "pin", "invitation"}) {
            jdbc.sql("DELETE FROM " + table + " WHERE member_id = ?").param(member.getId()).update();
        }
    }

    @Override
    public void onFamilyDelete(Long familyId) {
        for (String table : new String[] {"account", "pin", "invitation"}) {
            jdbc.sql("DELETE FROM " + table + " WHERE member_id IN (SELECT id FROM member WHERE family_id = ?)").param(familyId).update();
        }
    }
}
