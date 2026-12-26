package com.family.app.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;

import com.family.app.IntegrationTest;
import com.family.app.common.DomainException;
import com.family.app.member.Member;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AgendaTest extends IntegrationTest {

    @Autowired
    RequestService requestService;
    @Autowired
    DecisionService decisionService;

    Callable<RequestView> decide(long memberId, Long requestId, Decision decision) {
        Member member = member(memberId);
        return () -> decisionService.decide(member, requestId, decision, "이유");
    }

    Long submit(long requesterId, Long... approverIds) {
        return requestService.submit(member(requesterId), agenda(UUID.randomUUID(), approverIds)).id();
    }

    @RepeatedTest(10)
    void 마지막_두_명이_동시에_승인해도_승인으로_끝난다() throws Exception {
        Long id = submit(MOM, DAD, MINJUN);

        var results = together(decide(DAD, id, Decision.APPROVED), decide(MINJUN, id, Decision.APPROVED));

        assertThat(results).allMatch(r -> r.state() == Future.State.SUCCESS);
        assertThat(jdbc.queryForObject("SELECT status FROM family_request WHERE id = ?", String.class, id)).isEqualTo("APPROVED");
    }

    @Test
    void 한_명만_승인하면_대기고_같은_사람이_두_번_승인할_수_없다() throws Exception {
        Long id = submit(MOM, DAD, MINJUN);

        assertThat(decide(DAD, id, Decision.APPROVED).call().status()).isEqualTo(RequestStatus.PENDING);
        assertThatThrownBy(decide(DAD, id, Decision.APPROVED)::call).isInstanceOf(DomainException.class);

        assertThat(decide(MINJUN, id, Decision.APPROVED).call().status()).isEqualTo(RequestStatus.APPROVED);
        assertThat(count("allowance_entry")).isZero();
    }

    @Test
    void 아이도_살림지기의_의제를_반려할_수_있고_그러면_바로_끝난다() throws Exception {
        Long id = submit(MOM, DAD, MINJUN);

        assertThat(decide(MINJUN, id, Decision.REJECTED).call().status()).isEqualTo(RequestStatus.REJECTED);
        assertThatThrownBy(decide(DAD, id, Decision.APPROVED)::call).isInstanceOf(DomainException.class);
    }

    @Test
    void 결정자로_고르지_않은_가족은_결정할_수_없고_구성원에게는_보이지도_않는다() {
        Long id = submit(MOM, MINJUN);

        assertThatThrownBy(decide(DAD, id, Decision.APPROVED)::call).isInstanceOf(DomainException.class);
        assertThat(get(MINJUN, "/api/requests")).bodyJson().extractingPath("$").asArray().hasSize(1);
        assertThat(get(SEOYEON, "/api/requests")).bodyJson().extractingPath("$").asArray().isEmpty();
        assertThat(get(SEOYEON, "/api/requests/" + id)).hasStatus(404);
    }

    @Test
    void 가족_모두에게_보인_의제는_구성원도_보지만_결정은_고른_사람만_한다() {
        AgendaSubmit open = new AgendaSubmit(UUID.randomUUID(), "주말에 뭐 먹지", "같이 정하자", Set.of(MINJUN), true, null);
        Long id = requestService.submit(member(MOM), open).id();

        assertThat(get(SEOYEON, "/api/requests")).bodyJson().extractingPath("$[0].openToFamily").isEqualTo(true);
        assertThat(get(SEOYEON, "/api/requests/" + id)).hasStatusOk();
        assertThatThrownBy(decide(SEOYEON, id, Decision.APPROVED)::call).isInstanceOf(DomainException.class);
        assertThat(get(NEIGHBOR, "/api/requests/" + id)).hasStatus(404);
    }

    @Test
    void 나_자신이나_다른_가족이나_없는_사람은_결정자로_고를_수_없다() {
        for (Long wrong : new Long[] {MOM, NEIGHBOR, 999L}) {
            assertThatThrownBy(() -> submit(MOM, DAD, wrong)).isInstanceOf(DomainException.class);
        }
        String nobody = """
                {"idempotencyKey": "%s", "title": "여행", "reason": "가자", "approverIds": []}
                """.formatted(UUID.randomUUID());
        assertThat(post(MOM, "/api/requests/agenda", nobody)).hasStatus(400);
        assertThat(count("family_request")).isZero();
    }
}
