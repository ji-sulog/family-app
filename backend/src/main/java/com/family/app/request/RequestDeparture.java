package com.family.app.request;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.DepartureListener;
import com.family.app.member.Member;

import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 나가는 사람 때문에 끝나지 않는 결재가 생기지 않게 한다. */
@Component
@Order(2) // 승인된 요청을 가리키는 용돈 기록이 먼저 지워져야 한다
class RequestDeparture implements DepartureListener {

    private final FamilyRequestRepository requests;
    private final JdbcClient jdbc;

    RequestDeparture(FamilyRequestRepository requests, JdbcClient jdbc) {
        this.requests = requests;
        this.jdbc = jdbc;
    }

    @Override
    public void onLeave(Member member) {
        if (requests.existsWaitingFor(member.getId())) {
            throw new DomainException(Kind.CONFLICT, "내 결정을 기다리는 요청이 있어요. 먼저 승인하거나 거절해주세요.");
        }
        // 결정과 같은 행을 잠근다. 그 사이 결정됐으면 그 결과를 그대로 둔다
        requests.findPendingIds(member.getId()).stream().map(requests::findByIdForUpdate)
                .forEach(r -> r.orElseThrow().withdrawByLeaving());
    }

    @Override
    public void onFamilyDelete(Long familyId) {
        for (String table : new String[] {"request_approver", "allowance_request"}) {
            jdbc.sql("DELETE FROM " + table + " WHERE request_id IN (SELECT id FROM family_request WHERE family_id = ?)")
                    .param(familyId).update();
        }
        jdbc.sql("DELETE FROM family_request WHERE family_id = ?").param(familyId).update();
    }
}
