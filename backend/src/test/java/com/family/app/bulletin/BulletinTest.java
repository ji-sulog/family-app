package com.family.app.bulletin;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;

import com.family.app.IntegrationTest;
import com.family.app.push.Notice;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@RecordApplicationEvents
class BulletinTest extends IntegrationTest {

    @Autowired
    Clock clock;
    @Autowired
    ApplicationEvents events;

    private MvcTestResult write(long memberId, UUID key, String body, int daysLater) {
        return post(memberId, "/api/bulletins", "{\"idempotencyKey\":\"%s\",\"body\":\"%s\",\"showUntil\":\"%s\"}"
                .formatted(key, body, LocalDate.now(clock).plusDays(daysLater)));
    }

    private long write(long memberId, String body) throws Exception {
        MvcTestResult sent = write(memberId, UUID.randomUUID(), body, 7);
        assertThat(sent).hasStatusOk();
        return id(sent);
    }

    private static long id(MvcTestResult sent) throws Exception {
        return ((Number) JsonPath.read(sent.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private MvcTestResult check(long memberId, long id) {
        return post(memberId, "/api/bulletins/" + id + "/check", "");
    }

    private MvcTestResult remove(long memberId, long id) {
        return delete(memberId, "/api/bulletins/" + id);
    }

    /** 날짜를 기다릴 수 없어서 붙여둘 날을 당긴다. */
    private void showUntil(long id, int daysLater) {
        jdbc.update("UPDATE bulletin SET show_until = ? WHERE id = ?", LocalDate.now(clock).plusDays(daysLater), id);
    }

    @Test
    void 가족_모두가_보고_다른_가족은_어떤_길로도_볼_수_없다() throws Exception {
        long id = write(MINJUN, "  토요일 할머니 생신, 6시 출발  ");

        for (long member : List.of(MOM, DAD, MINJUN, SEOYEON)) {
            assertThat(get(member, "/api/bulletins/now")).bodyJson().extractingPath("$[0].body").isEqualTo("토요일 할머니 생신, 6시 출발");
            assertThat(get(member, "/api/bulletins")).bodyJson().extractingPath("$.bulletins[0].authorName").isEqualTo("민준");
        }
        assertThat(get(NEIGHBOR, "/api/bulletins/now")).bodyJson().extractingPath("$").asArray().isEmpty();
        assertThat(get(NEIGHBOR, "/api/bulletins")).bodyJson().extractingPath("$.bulletins").asArray().isEmpty();
        assertThat(check(NEIGHBOR, id)).hasStatus(404);
        assertThat(remove(NEIGHBOR, id)).hasStatus(404);
        assertThat(count("bulletin_check")).isZero();
        assertThat(mvc.get().uri("/api/bulletins/now")).hasStatus(401);
    }

    @Test
    void 고른_날까지만_홈에_보이고_지난_것은_모두_보기에_남는다() throws Exception {
        long id = write(MOM, "분리수거는 화요일");
        showUntil(id, 0);
        assertThat(get(MINJUN, "/api/bulletins/now")).bodyJson().extractingPath("$.length()").isEqualTo(1);

        showUntil(id, -1);
        assertThat(get(MINJUN, "/api/bulletins/now")).bodyJson().extractingPath("$").asArray().isEmpty();
        var all = assertThat(get(MINJUN, "/api/bulletins")).bodyJson();
        all.extractingPath("$.bulletins[0].past").isEqualTo(true);
        all.extractingPath("$.bulletins[0].myTurn").isEqualTo(false);
    }

    @Test
    void 내용이_없거나_길거나_날짜가_벗어나면_올리지_않는다() {
        assertThat(write(MOM, UUID.randomUUID(), "가".repeat(200), 30)).hasStatusOk();
        assertThat(write(MOM, UUID.randomUUID(), "오늘까지", 0)).hasStatusOk();
        for (MvcTestResult bad : List.of(write(MOM, UUID.randomUUID(), "가".repeat(201), 7), write(MOM, UUID.randomUUID(), "   ", 7),
                write(MOM, UUID.randomUUID(), "어제까지", -1), write(MOM, UUID.randomUUID(), "너무 멀리", 31),
                post(MOM, "/api/bulletins", "{\"idempotencyKey\":\"%s\",\"body\":\"날짜 없음\"}".formatted(UUID.randomUUID())))) {
            assertThat(bad).hasStatus(400);
        }
        assertThat(count("bulletin")).isEqualTo(2);
    }

    @Test
    void 같은_키로_동시에_두_번_올려도_하나고_둘_다_같은_공지를_받는다() throws Exception {
        UUID key = UUID.randomUUID();
        Callable<MvcTestResult> send = () -> write(MOM, key, "한 번만", 7);
        var results = together(send, send);

        assertThat(results.get(0).get()).hasStatusOk();
        assertThat(results.get(1).get()).hasStatusOk();
        assertThat(id(results.get(0).get())).isEqualTo(id(results.get(1).get()));
        assertThat(count("bulletin")).isEqualTo(1);
        assertThat(events.stream(Notice.class)).hasSize(1);
        assertThat(write(DAD, key, "남의 키", 7)).hasStatus(409);
    }

    @Test
    void 누가_확인했고_누가_아직인지_보인다() throws Exception {
        long first = write(MOM, "먼저 올린 것");
        long second = write(MOM, "나중에 올린 것");
        assertThat(check(MINJUN, second)).hasStatus(204);
        assertThat(check(MOM, second)).as("올린 사람은 세지 않는다").hasStatus(204);

        var mine = assertThat(get(MINJUN, "/api/bulletins/now")).bodyJson();
        mine.extractingPath("$[*].id").asArray().as("확인할 것이 먼저다").containsExactly((int) first, (int) second);
        mine.extractingPath("$[*].myTurn").asArray().containsExactly(true, false);
        var hers = assertThat(get(MOM, "/api/bulletins/now")).bodyJson();
        hers.extractingPath("$[*].myTurn").asArray().containsExactly(false, false);
        hers.extractingPath("$[0].checked").asArray().containsExactly("민준");
        hers.extractingPath("$[0].waiting").asArray().containsExactly("아빠", "서연");
        assertThat(count("bulletin_check")).isEqualTo(1);
    }

    @Test
    void 동시에_두_번_확인해도_한_번이고_다시_눌러도_처음_시각이_남는다() throws Exception {
        long id = write(MOM, "확인해주세요");
        Callable<MvcTestResult> press = () -> check(MINJUN, id);
        for (var result : together(press, press)) {
            assertThat(result.get()).hasStatus(204);
        }
        jdbc.update("UPDATE bulletin_check SET checked_at = '2026-01-01T00:00:00Z'");
        assertThat(check(MINJUN, id)).hasStatus(204);
        assertThat(jdbc.queryForObject("SELECT checked_at = '2026-01-01T00:00:00Z' FROM bulletin_check", Boolean.class)).isTrue();
    }

    @Test
    void 확인과_내리기가_겹쳐도_오류가_나지_않는다() throws Exception {
        for (int i = 0; i < 10; i++) {
            long id = write(MOM, "곧 내려요");
            var results = together(() -> check(MINJUN, id), () -> remove(MOM, id));
            assertThat(results.get(0).get().getResponse().getStatus()).isIn(204, 404);
            assertThat(results.get(1).get()).hasStatus(204);
        }
        assertThat(count("bulletin")).isZero();
        assertThat(count("bulletin_check")).isZero();
    }

    @Test
    void 올린_사람과_살림지기만_내릴_수_있다() throws Exception {
        long id = write(MINJUN, "민준이 올린 것");
        assertThat(get(SEOYEON, "/api/bulletins/now")).bodyJson().extractingPath("$[0].canRemove").isEqualTo(false);
        assertThat(remove(SEOYEON, id)).hasStatus(403);
        assertThat(get(DAD, "/api/bulletins/now")).bodyJson().extractingPath("$[0].canRemove").isEqualTo(true);
        assertThat(remove(DAD, id)).hasStatus(204);
        assertThat(remove(DAD, id)).hasStatus(404);

        assertThat(remove(MINJUN, write(MINJUN, "내가 내릴 것"))).hasStatus(204);
        assertThat(count("bulletin")).isZero();
    }

    @Test
    void 나중에_들어온_가족도_보고_나간_가족과_들어오지_않은_가족은_세지_않는다() throws Exception {
        write(MOM, "우리 집 와이파이는 냉장고에 붙어 있어요");
        jdbc.update("INSERT INTO member (id, family_id, role, name, birth_date, visibility, joined_at) VALUES (103, 1, 'MEMBER', '할머니', '1950-01-01', 'FULL', now())");
        jdbc.update("INSERT INTO member (id, family_id, role, name, birth_date, visibility) VALUES (104, 1, 'MEMBER', '삼촌', '1990-01-01', 'FULL')");
        jdbc.update("INSERT INTO member (id, family_id, role, name, birth_date, visibility, joined_at, left_at) VALUES (105, 1, 'MEMBER', '나간 가족', NULL, 'FULL', now(), now())");

        assertThat(get(103, "/api/bulletins/now")).bodyJson().extractingPath("$[0].waiting").asArray().containsExactly("아빠", "민준", "서연", "할머니");
    }

    @Test
    void 알림에는_올린_사람만_적고_내용은_넣지_않는다() throws Exception {
        write(MOM, "병원 예약 3시");
        assertThat(events.stream(Notice.class)).containsExactly(new Notice(List.of(DAD, MINJUN, SEOYEON), "엄마: 공지를 올렸어요", "/bulletins"));
    }

    @Test
    void 붙어_있는_것은_스무_개까지고_지난_것은_세지_않는다() throws Exception {
        long oldest = write(MOM, "첫 공지");
        for (int i = 1; i < BulletinWriter.MAX_SHOWN; i++) {
            write(MOM, "공지 " + i);
        }
        assertThat(write(DAD, UUID.randomUUID(), "하나 더", 7)).hasStatus(409);
        showUntil(oldest, -1);
        assertThat(write(DAD, UUID.randomUUID(), "하나 더", 7)).hasStatusOk();
    }

    @Test
    void 모두_보기는_서른_개씩_최근_것부터_준다() throws Exception {
        for (int i = 0; i < 31; i++) {
            jdbc.update("INSERT INTO bulletin (family_id, author_id, body, show_until, idempotency_key, posted_at) VALUES (1, 1, ?, '2026-01-01', ?, now())",
                    "지난 " + i, UUID.randomUUID().toString());
        }
        String page = get(MOM, "/api/bulletins").getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(JsonPath.<Boolean>read(page, "$.hasMore")).isTrue();
        assertThat(JsonPath.<String>read(page, "$.bulletins[0].body")).isEqualTo("지난 30");
        int last = JsonPath.read(page, "$.bulletins[29].id");
        var next = assertThat(get(MOM, "/api/bulletins?before=" + last)).bodyJson();
        next.extractingPath("$.bulletins[*].body").asArray().containsExactly("지난 0");
        next.extractingPath("$.hasMore").isEqualTo(false);
    }
}
