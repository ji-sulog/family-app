package com.family.app.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.Future;

import com.family.app.IntegrationTest;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

class WithdrawTest extends IntegrationTest {

    @Autowired
    RequestService requestService;
    @Autowired
    DecisionService decisionService;

    MvcTestResult withdraw(long memberId, Long id) {
        return post(memberId, "/api/requests/" + id + "/withdraw", "");
    }

    Long allowanceRequest() {
        return requestService.submit(member(MINJUN), allowance(UUID.randomUUID())).id();
    }

    @Test
    void 거두면_기록은_남고_아무도_결정할_수_없고_새_결과로_알리지_않는다() {
        Long id = allowanceRequest();

        assertThat(withdraw(MINJUN, id)).hasStatusOk().bodyJson().extractingPath("$.status").isEqualTo("WITHDRAWN");

        assertThat(post(MOM, "/api/requests/" + id + "/decision", "{\"decision\":\"APPROVED\"}")).hasStatus(409);
        assertThat(withdraw(MINJUN, id)).hasStatus(409);
        assertThat(count("allowance_entry")).isZero();
        assertThat(get(MINJUN, "/api/requests")).bodyJson().extractingPath("$[0].newResult").isEqualTo(false);
        assertThat(jdbc.queryForObject("SELECT result_seen_at IS NOT NULL FROM family_request", Boolean.class)).isTrue();
    }

    @Test
    void 올린_사람만_거둘_수_있다() {
        Long id = allowanceRequest();

        assertThat(withdraw(MOM, id)).hasStatus(403);
        assertThat(withdraw(SEOYEON, id)).hasStatus(404);
        assertThat(withdraw(NEIGHBOR, id)).hasStatus(404);
        assertThat(jdbc.queryForObject("SELECT status FROM family_request", String.class)).isEqualTo("PENDING");
    }

    @Test
    void 한_명이라도_승인한_의제는_거둘_수_없다() {
        Long id = requestService.submit(member(MINJUN), agenda(UUID.randomUUID(), MOM, DAD)).id();
        decisionService.decide(member(MOM), id, Decision.APPROVED, null);

        assertThat(withdraw(MINJUN, id)).hasStatus(409);
    }

    @Test
    void 거둔_요청은_고쳐서_다시_올릴_수_있다() {
        Long id = allowanceRequest();
        withdraw(MINJUN, id);

        RequestView again = requestService.submit(member(MINJUN),
                new AllowanceSubmit(UUID.randomUUID(), 5_000L, "금액을 잘못 적었어요", null, id));

        assertThat(again.previousRequestId()).isEqualTo(id);
        assertThat(again.status()).isEqualTo(RequestStatus.PENDING);
    }

    @RepeatedTest(10)
    void 거두기와_승인이_동시에_오면_하나만_반영된다() throws Exception {
        Long id = allowanceRequest();
        var minjun = member(MINJUN);
        var mom = member(MOM);

        var results = together(() -> decisionService.withdraw(minjun, id),
                () -> decisionService.decide(mom, id, Decision.APPROVED, null));

        assertThat(results).filteredOn(r -> r.state() == Future.State.SUCCESS).hasSize(1);
        String status = jdbc.queryForObject("SELECT status FROM family_request", String.class);
        assertThat(count("allowance_entry")).isEqualTo(status.equals("APPROVED") ? 1 : 0);
    }
}
