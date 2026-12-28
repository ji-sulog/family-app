package com.family.app.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Future;

import com.family.app.IntegrationTest;
import com.family.app.request.AgendaSubmit;
import com.family.app.request.ClosureSubmit;
import com.family.app.request.Decision;
import com.family.app.request.DecisionService;
import com.family.app.request.RequestService;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/** 나가기와 가구 탈퇴. 이름까지 바뀌므로 예시 가족 대신 매번 새 가족을 만든다. */
class DepartureTest extends IntegrationTest {

    private static final long FAMILY = 100, HER = 101, HIM = 102, UNCLE = 103, NOT_YET = 104;
    private static final String PIN = "{\"pin\":\"2580\"}";

    @Autowired
    RequestService requestService;
    @Autowired
    DecisionService decisionService;
    @Autowired
    MemberDeparture departure;
    @Autowired
    FamilyClosing closing;

    @BeforeEach
    void newFamily() {
        jdbc.update("INSERT INTO family (id, name) VALUES (?, '새집')", FAMILY);
        jdbc.update("""
                INSERT INTO member (id, family_id, role, name, birth_date, visibility, joined_at) VALUES
                (101, 100, 'KEEPER', '아내', NULL, NULL, now() - interval '8 days'), (102, 100, 'KEEPER', '남편', NULL, NULL, now() - interval '8 days'),
                (103, 100, 'MEMBER', '삼촌', '1990-01-01', 'FULL', now()), (104, 100, 'KEEPER', '할머니', NULL, NULL, NULL)
                """);
    }

    Long allowanceOf(long memberId) {
        return requestService.submit(member(memberId), allowance(UUID.randomUUID())).id();
    }

    Long closure() {
        return requestService.submit(member(HER), new ClosureSubmit(UUID.randomUUID(), "이제 안 써요", null)).id();
    }

    String status(Long id) {
        return jdbc.queryForObject("SELECT status FROM family_request WHERE id = ?", String.class, id);
    }

    int rows(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    @Test
    void 나가면_이름과_로그인은_지워지고_가족의_기록은_남는다() {
        decisionService.decide(member(HER), allowanceOf(UNCLE), Decision.APPROVED, null);
        Long waiting = allowanceOf(UNCLE);
        jdbc.update("INSERT INTO account (member_id, login_id, password_hash) VALUES (103, 'uncle', 'x')");
        jdbc.update("INSERT INTO invitation (member_id, code_hash, expires_at, issued_by) VALUES (104, 'h', now(), 103)");
        jdbc.update("INSERT INTO memo (member_id, body, idempotency_key, written_at) VALUES (101, '아내의 메모', 'a', now()), (103, '삼촌의 메모', 'b', now())");

        assertThat(post(UNCLE, "/api/me/leave", PIN)).hasStatus(204);

        assertThat(jdbc.queryForMap("SELECT name, birth_date FROM member WHERE id = 103"))
                .containsEntry("name", "나간 가족").containsEntry("birth_date", null);
        assertThat(count("account") + count("invitation")).isZero();
        assertThat(jdbc.queryForList("SELECT body FROM memo", String.class)).containsExactly("아내의 메모");
        assertThat(get(UNCLE, "/api/me")).hasStatus(401);
        assertThat(status(waiting)).isEqualTo("WITHDRAWN");
        assertThat(get(HER, "/api/members")).bodyJson().extractingPath("$").asArray().hasSize(3);
        assertThat(get(HER, "/api/requests")).bodyJson().extractingPath("$[0].requesterName").isEqualTo("나간 가족");
        // 이미 쓴 돈이므로 그 달의 합계는 그대로다
        String month = java.time.YearMonth.now(java.time.ZoneId.of("Asia/Seoul")).toString();
        assertThat(get(HER, "/api/spending/" + month)).bodyJson().extractingPath("$.total").isEqualTo(3000);
        assertThat(get(HER, "/api/spending/2020-01")).bodyJson().extractingPath("$.allowances").asArray().isEmpty();
    }

    @Test
    void 나가면_받은_편지는_남고_도착_전_편지와_나에게_쓴_편지는_지워진다() {
        jdbc.update("""
                INSERT INTO letter (id, sender_id, body, idempotency_key, sent_at, arrives_at) VALUES
                (900, 103, '받은 편지', 'a', now(), now()), (901, 103, '생일 편지', 'b', now(), now() + interval '1 day'),
                (902, 103, '나에게', 'c', now(), now()), (903, 101, '삼촌에게', 'd', now(), now() + interval '1 day')
                """);
        jdbc.update("INSERT INTO letter_recipient (letter_id, member_id) VALUES (900, 101), (901, 101), (902, 103), (903, 103)");

        assertThat(post(UNCLE, "/api/me/leave", PIN)).hasStatus(204);

        assertThat(jdbc.queryForList("SELECT id FROM letter ORDER BY id", Long.class)).containsExactly(900L, 903L);
        assertThat(count("letter_recipient")).isEqualTo(2);
    }

    @Test
    void 나간_사람은_다시_초대하거나_결정자로_고를_수_없다() {
        post(UNCLE, "/api/me/leave", PIN);

        assertThat(post(HER, "/api/members/103/invitation", "")).hasStatus(404);
        assertThat(delete(HER, "/api/members/103")).hasStatus(404);
        assertThat(put(HER, "/api/members/103/visibility", "{\"visibility\":\"FULL\"}")).hasStatus(404);
        assertThat(post(HER, "/api/requests/agenda", """
                {"idempotencyKey": "%s", "title": "여행", "reason": "가자", "approverIds": [103], "openToFamily": false}
                """.formatted(UUID.randomUUID()))).hasStatus(400);
    }

    @Test
    void 내_결정을_기다리는_요청이_있으면_나갈_수_없다() {
        Long id = allowanceOf(UNCLE);

        assertThat(post(HIM, "/api/me/leave", PIN)).hasStatus(409);
        decisionService.decide(member(HER), id, Decision.APPROVED, null);
        assertThat(post(HIM, "/api/me/leave", PIN)).hasStatus(204);
    }

    @RepeatedTest(5)
    void 살림지기_둘이_동시에_나가도_한_명은_남는다() throws Exception {
        var her = member(HER);
        var him = member(HIM);

        var results = together(() -> { departure.leave(her); return 1; }, () -> { departure.leave(him); return 1; });

        assertThat(results).filteredOn(r -> r.state() == Future.State.SUCCESS).hasSize(1);
        assertThat(rows("SELECT count(*) FROM member WHERE family_id = 100 AND role = 'KEEPER' AND joined_at IS NOT NULL AND left_at IS NULL")).isEqualTo(1);
    }

    @RepeatedTest(10)
    void 나가는_사람이_동시에_올라온_요청의_결정자로_남지_않는다() throws Exception {
        var her = member(HER);
        var uncle = member(UNCLE);
        var agenda = new AgendaSubmit(UUID.randomUUID(), "이사", "넓은 집으로", Set.of(UNCLE), false, null);

        together(() -> { departure.leave(uncle); return null; }, () -> requestService.submit(her, agenda));

        assertThat(rows("""
                SELECT count(*) FROM family_request r JOIN request_approver a ON a.request_id = r.id JOIN member m ON m.id = a.member_id
                WHERE r.status = 'PENDING' AND a.decision IS NULL AND m.left_at IS NOT NULL
                """)).isZero();
    }

    @Test
    void 가구_탈퇴는_들어와_있는_다른_살림지기가_모두_승인해야_정해진다() {
        Long id = closure();

        // 아직 들어오지 않은 할머니와 구성원인 삼촌은 결정하지 않는다
        assertThat(jdbc.queryForList("SELECT member_id FROM request_approver", Long.class)).containsExactly(HIM);
        assertThat(count("family_closing")).isZero();
        assertThat(post(HIM, "/api/requests/closure", "{\"idempotencyKey\":\"%s\",\"reason\":\"나도\"}".formatted(UUID.randomUUID()))).hasStatus(409);
        assertThat(post(UNCLE, "/api/requests/closure", "{\"idempotencyKey\":\"%s\",\"reason\":\"나도\"}".formatted(UUID.randomUUID()))).hasFailed();
        assertThat(post(HER, "/api/family/closing", PIN)).hasStatus(409);

        decisionService.decide(member(HIM), id, Decision.APPROVED, null);

        assertThat(get(UNCLE, "/api/family/closing")).bodyJson().extractingPath("$.closesAt").isNotNull();
        assertThat(closing.closesAt(FAMILY).orElseThrow())
                .isBetween(Instant.now().plus(Duration.ofDays(7)).minusSeconds(60), Instant.now().plus(Duration.ofDays(7)));
    }

    /** 아내가 남편의 새 링크를 만들어 직접 연다. 그 뒤로 남편의 이름으로 하는 일은 사실 아내가 하는 것이다. */
    void herOpensHisLink() throws Exception {
        String made = post(HER, "/api/members/102/invitation?replace=true", "").getResponse().getContentAsString();
        assertThat(mvc.post().uri("/api/auth/join").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"%s\",\"pin\":\"2580\"}".formatted(JsonPath.<String>read(made, "$.token"))).exchange()).hasStatus(204);
    }

    void daysAfterHisLink(int days) {
        jdbc.update("UPDATE member SET joined_at = now() - make_interval(days => ?) WHERE id = 102", days);
    }

    @Test
    void 다른_살림지기의_새_링크로_들어가_혼자_탈퇴를_승인할_수_없다() throws Exception {
        Long id = closure();
        herOpensHisLink();

        assertThatThrownBy(() -> decisionService.decide(member(HIM), id, Decision.APPROVED, null)).hasMessageContaining("7일이 지나야");
        daysAfterHisLink(6);
        assertThatThrownBy(() -> decisionService.decide(member(HIM), id, Decision.APPROVED, null)).hasMessageContaining("7일이 지나야");
        assertThat(status(id)).isEqualTo("PENDING");
        assertThat(count("family_closing")).isZero();

        daysAfterHisLink(8);
        decisionService.decide(member(HIM), id, Decision.APPROVED, null);
        assertThat(count("family_closing")).isEqualTo(1);
    }

    @Test
    void 새_링크로_들어온_살림지기도_탈퇴를_거절하고_다른_요청은_승인할_수_있다() throws Exception {
        Long id = closure();
        herOpensHisLink();

        decisionService.decide(member(HIM), allowanceOf(UNCLE), Decision.APPROVED, null);
        decisionService.decide(member(HIM), id, Decision.REJECTED, "나는 반대");

        assertThat(status(id)).isEqualTo("REJECTED");
    }

    @Test
    void 다른_살림지기의_새_링크로_들어가_탈퇴를_올리고_자기가_승인할_수_없다() throws Exception {
        herOpensHisLink();

        assertThatThrownBy(() -> requestService.submit(member(HIM), new ClosureSubmit(UUID.randomUUID(), "남편인 척", null)))
                .hasMessageContaining("7일이 지나야");
        assertThat(count("family_request")).isZero();
    }

    @Test
    void 다른_살림지기의_새_링크로_들어가_대신_나가도_바로_혼자_정할_수_없다() throws Exception {
        herOpensHisLink();
        departure.leave(member(HIM));

        assertThat(post(HER, "/api/family/closing", PIN)).hasStatus(409);
        assertThat(count("family_closing")).isZero();
    }

    @Test
    void 살림지기가_혼자면_바로_정하고_취소하면_지워지지_않는다() {
        post(HIM, "/api/me/leave", PIN);
        assertThat(post(HER, "/api/me/leave", PIN)).hasStatus(409);
        assertThat(post(UNCLE, "/api/family/closing", PIN)).hasStatus(403);
        jdbc.update("UPDATE member SET left_at = now() - interval '8 days' WHERE id = 102");
        assertThat(post(HER, "/api/family/closing", PIN)).hasStatusOk();

        assertThat(delete(UNCLE, "/api/family/closing")).hasStatus(403);
        assertThat(delete(HER, "/api/family/closing")).hasStatusOk().bodyJson().extractingPath("$.closesAt").isNull();
        closing.deleteDue();
        assertThat(rows("SELECT count(*) FROM family WHERE id = 100")).isEqualTo(1);
    }

    @Test
    void 때가_되면_그_집의_기록만_모두_지운다() {
        fillEveryTable();
        long others = count("member") - 4;
        Long id = requestService.submit(member(MINJUN), allowance(UUID.randomUUID())).id();
        closing.schedule(FAMILY);

        closing.deleteDue();
        assertThat(rows("SELECT count(*) FROM family WHERE id = 100")).as("아직 7일이 지나지 않았다").isEqualTo(1);

        jdbc.update("UPDATE family_closing SET closes_at = now() - interval '1 minute'");
        closing.deleteDue();

        assertThat(rows("SELECT count(*) FROM family WHERE id = 100")).isZero();
        assertThat(count("member")).isEqualTo((int) others);
        assertThat(jdbc.queryForList("SELECT id FROM family_request", Long.class)).containsExactly(id);
        for (String table : new String[] {"letter", "letter_recipient", "memo", "photo", "photo_image", "bulletin", "bulletin_check", "allowance_entry", "family_expense",
                "spending_change", "account", "pin", "invitation", "push_subscription", "helper_usage", "family_closing"}) {
            assertThat(count(table)).as(table).isZero();
        }
        assertThat(get(HER, "/api/me")).hasStatus(401);
    }

    @Test
    void 새_표가_가족을_가리키면_위의_시험에도_더해야_한다() {
        assertThat(jdbc.queryForList("""
                SELECT DISTINCT conrelid::regclass::text FROM pg_constraint
                WHERE contype = 'f' AND confrelid IN ('family'::regclass, 'member'::regclass) ORDER BY 1
                """, String.class)).containsExactly("account", "allowance_entry", "bulletin", "bulletin_check", "family_closing", "family_expense", "family_request",
                "helper_usage", "invitation", "letter", "letter_recipient", "member", "memo", "photo", "pin", "push_subscription", "request_approver", "spending_change");
    }

    private void fillEveryTable() {
        decisionService.decide(member(HER), allowanceOf(UNCLE), Decision.APPROVED, null);
        Long rejected = allowanceOf(UNCLE);
        decisionService.decide(member(HER), rejected, Decision.REJECTED, "다음에");
        jdbc.update("""
                INSERT INTO family_request (family_id, requester_id, type, title, reason, status, previous_request_id, idempotency_key, created_at)
                VALUES (100, 103, 'ALLOWANCE', '용돈 요청', '다시', 'PENDING', ?, 'k', now())""", rejected);
        jdbc.update("INSERT INTO family_expense (family_id, expense_month, category, amount) VALUES (100, '2026-12', 'LIVING', 1)");
        jdbc.update("INSERT INTO spending_change (family_id, expense_month, member_id, changed_by, changed_at) VALUES (100, '2026-12', 103, 101, now())");
        jdbc.update("INSERT INTO account (member_id, login_id, password_hash) VALUES (101, 'her', 'x')");
        jdbc.update("INSERT INTO push_subscription VALUES ('e', 103, 0, 'k', 'a', now())");
        jdbc.update("INSERT INTO helper_usage VALUES (103, now(), 1)");
        jdbc.update("INSERT INTO pin (member_id, pin_hash) VALUES (101, 'x')");
        jdbc.update("INSERT INTO invitation (member_id, code_hash, expires_at, issued_by) VALUES (104, 'h', now(), 101)");
        jdbc.update("INSERT INTO letter (id, sender_id, body, idempotency_key, sent_at, arrives_at) VALUES (900, 101, '안녕', 'a', now(), now())");
        jdbc.update("INSERT INTO letter (id, sender_id, reply_to_id, body, idempotency_key, sent_at, arrives_at) VALUES (901, 103, 900, '응', 'b', now(), now())");
        jdbc.update("INSERT INTO letter_recipient (letter_id, member_id) VALUES (900, 103), (901, 101)");
        jdbc.update("INSERT INTO memo (member_id, body, idempotency_key, written_at) VALUES (103, '혼잣말', 'd', now())");
        jdbc.update("INSERT INTO photo (id, family_id, uploader_id, caption, width, height, idempotency_key, uploaded_at) VALUES (900, 100, 103, '', 1, 1, 'p', now())");
        jdbc.update("INSERT INTO photo_image (photo_id, size, jpeg) VALUES (900, 'FULL', 'x')");
        jdbc.update("INSERT INTO bulletin (id, family_id, author_id, body, show_until, idempotency_key, posted_at) VALUES (900, 100, 103, '알림', now(), 'q', now())");
        jdbc.update("INSERT INTO bulletin_check VALUES (900, 101, now())");
    }
}
