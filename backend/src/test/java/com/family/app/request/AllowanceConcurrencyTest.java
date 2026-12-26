package com.family.app.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;

import com.family.app.IntegrationTest;
import com.family.app.common.DomainException;
import com.family.app.member.Member;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

class AllowanceConcurrencyTest extends IntegrationTest {

    @Autowired
    RequestService requestService;
    @Autowired
    DecisionService decisionService;

    Callable<RequestView> decide(long memberId, Long requestId, Decision decision) {
        Member member = member(memberId);
        return () -> decisionService.decide(member, requestId, decision, "이유");
    }

    long failures(List<Future<RequestView>> results) {
        return results.stream().filter(r -> r.state() == Future.State.FAILED)
                .peek(r -> assertThat(r.exceptionNow()).isInstanceOf(DomainException.class)).count();
    }

    @RepeatedTest(10)
    void 승인과_반려가_동시에_오면_하나만_반영된다() throws Exception {
        Long id = requestService.submit(member(MINJUN), allowance(UUID.randomUUID())).id();

        var results = together(decide(MOM, id, Decision.APPROVED), decide(DAD, id, Decision.REJECTED));

        assertThat(failures(results)).isEqualTo(1);
        String status = jdbc.queryForObject("SELECT status FROM family_request WHERE id = ?", String.class, id);
        List<String> decisions = jdbc.queryForList(
                "SELECT decision FROM request_approver WHERE request_id = ? AND decision IS NOT NULL", String.class, id);
        assertThat(decisions).containsExactly(status);
        assertThat(count("allowance_entry")).isEqualTo(status.equals("APPROVED") ? 1 : 0);
    }

    @RepeatedTest(10)
    void 둘이_동시에_승인해도_용돈은_한_번만_기록된다() throws Exception {
        Long id = requestService.submit(member(MINJUN), allowance(UUID.randomUUID())).id();

        var results = together(decide(MOM, id, Decision.APPROVED), decide(DAD, id, Decision.APPROVED));

        assertThat(failures(results)).isEqualTo(1);
        assertThat(count("allowance_entry")).isEqualTo(1);
    }

    @RepeatedTest(10)
    void 같은_키로_동시에_올려도_요청은_하나고_둘_다_같은_요청을_받는다() throws Exception {
        Member child = member(MINJUN);
        AllowanceSubmit cmd = allowance(UUID.randomUUID());

        var results = together(() -> requestService.submit(child, cmd), () -> requestService.submit(child, cmd));

        assertThat(results.get(0).resultNow().id()).isEqualTo(results.get(1).resultNow().id());
        assertThat(count("family_request")).isEqualTo(1);
        assertThat(count("allowance_request")).isEqualTo(1);
        assertThat(count("request_approver")).isEqualTo(2);
    }

    @Test
    void 다른_사람이_같은_키를_보내면_남의_요청을_돌려주지_않는다() {
        AllowanceSubmit cmd = allowance(UUID.randomUUID());
        requestService.submit(member(MINJUN), cmd);

        assertThatThrownBy(() -> requestService.submit(member(SEOYEON), cmd)).isInstanceOf(DomainException.class);
    }

    @Test
    void 중복이_아닌_제약_위반은_그대로_던진다() {
        AllowanceSubmit negative = new AllowanceSubmit(UUID.randomUUID(), -1L, "검증을 건너뛴 값", null, null);

        assertThatThrownBy(() -> requestService.submit(member(MINJUN), negative))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("family_request")).isZero();
    }

    @Test
    void 핸들러가_실패하면_승인도_취소된다() {
        Long id = requestService.submit(member(MINJUN), allowance(UUID.randomUUID())).id();
        // 같은 요청의 기록을 미리 넣어 핸들러의 저장이 유니크 제약에 걸리게 한다
        jdbc.update("INSERT INTO allowance_entry (member_id, request_id, expense_month, amount) VALUES (3, ?, '2026-12', 1)", id);

        assertThatThrownBy(decide(MOM, id, Decision.APPROVED)::call).isInstanceOf(DataIntegrityViolationException.class);

        assertThat(jdbc.queryForObject("SELECT status FROM family_request WHERE id = ?", String.class, id)).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM request_approver WHERE request_id = ? AND decision IS NOT NULL", Integer.class, id)).isZero();
    }
}
