package com.family.app.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.family.app.IntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

class AllowanceApiTest extends IntegrationTest {

    static String body(UUID key, String amount, String reason, Object previousId) {
        return """
                {"idempotencyKey": "%s", "amount": %s, "reason": "%s", "previousRequestId": %s}
                """.formatted(key, amount, reason, previousId);
    }

    long submit(long memberId, Object previousId) throws Exception {
        MvcTestResult result = post(memberId, "/api/requests/allowance",
                body(UUID.randomUUID(), "3000", "준비물", previousId));
        assertThat(result).hasStatusOk();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    @Test
    void 구성원이_올리면_두_살림지기가_결정자가_되고_승인하면_용돈에_기록된다() throws Exception {
        long id = submit(MINJUN, null);

        assertThat(get(DAD, "/api/requests/" + id)).bodyJson()
                .hasPathSatisfying("$.status", v -> v.assertThat().isEqualTo("PENDING"))
                .hasPathSatisfying("$.amount", v -> v.assertThat().isEqualTo(3000))
                .hasPathSatisfying("$.approvers.length()", v -> v.assertThat().isEqualTo(2));

        assertThat(post(MOM, "/api/requests/" + id + "/decision", "{\"decision\": \"APPROVED\"}")).hasStatusOk()
                .bodyJson().extractingPath("$.status").isEqualTo("APPROVED");
        // 결정한 뒤에도 결재란의 칸 순서는 그대로다
        assertThat(get(MINJUN, "/api/requests/" + id)).bodyJson().extractingPath("$.approvers[*].memberId").asArray()
                .containsExactly((int) MOM, (int) DAD);
        assertThat(jdbc.queryForMap("SELECT member_id, request_id, amount FROM allowance_entry"))
                .containsEntry("member_id", MINJUN).containsEntry("request_id", id).containsEntry("amount", 3000L);
        assertThat(post(DAD, "/api/requests/" + id + "/decision", "{\"decision\": \"APPROVED\"}")).hasStatus(409);
    }

    @Test
    void 이상한_금액이나_날짜는_저장하지_않고_거절한다() {
        String body = body(UUID.randomUUID(), "3000", "준비물", null);
        assertThat(post(MINJUN, "/api/requests/allowance", body.replace("3000", "3000.9"))).hasStatus(400);
        for (String when : new String[] {"+999999999-01-01T00:00:00Z", "2000-01-01T00:00:00Z"}) {
            assertThat(post(MINJUN, "/api/requests/allowance", body.replace("}", ", \"neededBy\": \"" + when + "\"}"))).hasStatus(400);
        }
        assertThat(count("family_request")).isZero();
        assertThat(post(MINJUN, "/api/requests/allowance",
                body.replace("}", ", \"neededBy\": \"" + Instant.now().plusSeconds(3600) + "\"}"))).hasStatusOk();
    }

    @Test
    void 반려된_요청은_그대로_두고_새_요청을_연결한다() throws Exception {
        long first = submit(MINJUN, null);
        assertThat(post(MOM, "/api/requests/" + first + "/decision", "{\"decision\": \"REJECTED\"}")).hasStatus(400);
        assertThat(post(MOM, "/api/requests/" + first + "/decision",
                "{\"decision\": \"REJECTED\", \"comment\": \"이유를 더 적어줘\"}")).hasStatusOk();

        assertThat(post(SEOYEON, "/api/requests/allowance", body(UUID.randomUUID(), "3000", "준비물", first))).hasStatus(400);
        long second = submit(MINJUN, first);

        assertThat(get(MINJUN, "/api/requests/" + second)).bodyJson().extractingPath("$.previousRequestId").isEqualTo((int) first);
        assertThat(get(MINJUN, "/api/requests/" + first)).bodyJson().extractingPath("$.status").isEqualTo("REJECTED");
    }

    @Test
    void 거절된_요청_하나에_다시_올린_요청은_하나만_남는다() throws Exception {
        long rejected = submit(MINJUN, null);
        post(DAD, "/api/requests/" + rejected + "/decision", "{\"decision\": \"REJECTED\", \"comment\": \"다음에\"}");
        UUID key = UUID.randomUUID();
        String retry = body(key, "2000", "준비물", rejected);

        // 두 기기에서 동시에 다시 올린다
        var results = together(() -> post(MINJUN, "/api/requests/allowance", retry),
                () -> post(MINJUN, "/api/requests/allowance", body(UUID.randomUUID(), "2500", "준비물", rejected)));
        assertThat(List.of(results.get(0).get().getResponse().getStatus(), results.get(1).get().getResponse().getStatus()))
                .containsExactlyInAnyOrder(200, 409);
        assertThat(count("family_request")).isEqualTo(2);

        // 답을 못 받아 같은 키로 다시 보낸 것은 처음 답을 돌려준다
        if (results.get(0).get().getResponse().getStatus() == 200) {
            assertThat(post(MINJUN, "/api/requests/allowance", retry)).hasStatusOk();
        }
        assertThat(count("family_request")).isEqualTo(2);
    }

    @Test
    void 끝난_결과는_올린_사람이_열어볼_때까지_새_결과로_알려준다() throws Exception {
        long id = submit(MINJUN, null);
        String uri = "/api/requests/" + id;
        // 대기 중에는 봤다고 해도 남지 않는다
        assertThat(post(MINJUN, uri + "/seen", "")).hasStatus(204);
        assertThat(get(MINJUN, uri)).bodyJson().extractingPath("$.newResult").isEqualTo(false);

        assertThat(post(MOM, uri + "/decision", "{\"decision\": \"APPROVED\"}")).bodyJson().extractingPath("$.newResult").isEqualTo(false);
        assertThat(post(DAD, uri + "/seen", "")).hasStatus(204);
        assertThat(get(MINJUN, "/api/requests")).bodyJson().extractingPath("$[0].newResult").isEqualTo(true);
        // 아이가 봤는지는 살림지기에게 알려주지 않는다
        assertThat(get(DAD, uri)).bodyJson().extractingPath("$.newResult").isEqualTo(false);

        assertThat(post(MINJUN, uri + "/seen", "")).hasStatus(204);
        assertThat(get(MINJUN, "/api/requests")).bodyJson().extractingPath("$[0].newResult").isEqualTo(false);
        assertThat(get(MINJUN, uri)).bodyJson().extractingPath("$.status").isEqualTo("APPROVED");
    }

    @Test
    void 결정자가_아니거나_다른_가족이면_결정할_수_없다() throws Exception {
        long id = submit(MINJUN, null);
        String approve = "{\"decision\": \"APPROVED\"}";

        assertThat(post(MINJUN, "/api/requests/" + id + "/decision", approve)).hasStatus(403);
        assertThat(post(SEOYEON, "/api/requests/" + id + "/decision", approve)).hasStatus(404);
        assertThat(post(NEIGHBOR, "/api/requests/" + id + "/decision", approve)).hasStatus(404);
        assertThat(count("allowance_entry")).isZero();
    }

    @Test
    void 살림지기는_가족의_요청을_구성원은_자기_요청만_본다() throws Exception {
        long mine = submit(MINJUN, null);
        long sisters = submit(SEOYEON, null);

        assertThat(get(MOM, "/api/requests")).bodyJson().extractingPath("$[*].id").asArray()
                .containsExactly((int) sisters, (int) mine);
        assertThat(get(MINJUN, "/api/requests")).bodyJson().extractingPath("$[*].id").asArray().containsExactly((int) mine);
        assertThat(get(NEIGHBOR, "/api/requests")).bodyJson().extractingPath("$").asArray().isEmpty();
        assertThat(get(MINJUN, "/api/requests/" + sisters)).hasStatus(404);
        assertThat(get(NEIGHBOR, "/api/requests/" + mine)).hasStatus(404);
    }

    @Test
    void 끝난_요청이_많이_쌓여도_대기_중인_요청과_안_열어본_결과는_남는다() throws Exception {
        long unread = submit(MINJUN, null);
        assertThat(post(MOM, "/api/requests/" + unread + "/decision", "{\"decision\": \"APPROVED\"}")).hasStatusOk();
        long waiting = submit(MINJUN, null);
        jdbc.update("""
                INSERT INTO family_request (family_id, requester_id, type, title, reason, status, idempotency_key, created_at, result_seen_at)
                SELECT 1, 3, 'AGENDA', '지난 일', '끝났다', 'APPROVED', gen_random_uuid(), now(), now() FROM generate_series(1, 120)
                """);

        assertThat(get(MOM, "/api/requests")).bodyJson().extractingPath("$[*].id").asArray().contains((int) waiting).hasSize(101);
        // 최근 것부터 보이는 순서는 그대로다
        assertThat(get(MINJUN, "/api/requests")).bodyJson().extractingPath("$[*].id").asArray()
                .hasSize(101).endsWith((int) waiting, (int) unread);
    }

    @Test
    void 잘못된_입력은_이유를_담아_거절한다() {
        assertThat(post(MINJUN, "/api/requests/allowance", body(UUID.randomUUID(), "0", "준비물", null)))
                .hasStatus(400).bodyJson().extractingPath("$.detail").isEqualTo("금액은 1원 이상이어야 해요.");
        assertThat(post(MINJUN, "/api/requests/allowance", body(UUID.randomUUID(), "3000", " ", null))).hasStatus(400);
        assertThat(post(MOM, "/api/requests/allowance", body(UUID.randomUUID(), "3000", "준비물", null))).hasStatus(403);
        assertThat(post(999, "/api/requests/allowance", body(UUID.randomUUID(), "3000", "준비물", null))).hasStatus(401);
        assertThat(mvc.get().uri("/api/requests")).hasStatus(401);
    }
}
