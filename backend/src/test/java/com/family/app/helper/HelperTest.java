package com.family.app.helper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.family.app.IntegrationTest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** 진짜 모델 대신 가짜 모델로 돌린다. 얼마나 잘 찾는지는 HelperQualityTest가 진짜 모델로 잰다. */
@Import(HelperTest.FakeModel.class)
@TestPropertySource(properties = {"app.helper.write-model=fake", "app.helper.write-timeout=3s",
        "app.helper.daily-per-member=3", "app.helper.daily-total=12"})
class HelperTest extends IntegrationTest {

    private static final String ASK = "용돈을 부탁하려면";

    interface Reply {
        String get() throws Exception;
    }

    record Call(String guide, String question) {
    }

    @TestConfiguration
    static class FakeModel implements HelperModel {

        final List<Call> calls = Collections.synchronizedList(new ArrayList<>());
        volatile Reply reply;
        volatile boolean broken;

        /** 두 글자씩 끊어 센다. 겹치는 글자가 많을수록 가깝다. */
        @Override
        public List<float[]> embed(List<String> texts) {
            if (broken) {
                throw new IllegalStateException("연결 안 됨");
            }
            return texts.stream().map(text -> {
                float[] v = new float[4096];
                for (int i = 0; i + 1 < text.length(); i++) {
                    v[Math.floorMod(text.substring(i, i + 2).hashCode(), v.length)]++;
                }
                double length = 0;
                for (float x : v) {
                    length += x * x;
                }
                for (int i = 0; i < v.length; i++) {
                    v[i] /= (float) Math.sqrt(length);
                }
                return v;
            }).toList();
        }

        @Override
        public String write(String guide, String question) throws Exception {
            calls.add(new Call(guide, question));
            return reply.get();
        }
    }

    @Autowired
    FakeModel model;
    @Autowired
    HelperService service;
    @Autowired
    Clock clock;

    @BeforeEach
    void ready() throws InterruptedException {
        model.calls.clear();
        model.broken = false;
        model.reply = () -> " 홈에서 '용돈 요청'을 눌러요. ";
        for (long end = System.nanoTime() + Duration.ofSeconds(10).toNanos(); !service.isOn() && System.nanoTime() < end;) {
            Thread.sleep(20);
        }
        assertThat(service.isOn()).as("설명서를 다 읽었다").isTrue();
    }

    MvcTestResult search(long memberId, String question) {
        return post(memberId, "/api/helper/search", "{\"question\":\"%s\"}".formatted(question));
    }

    MvcTestResult write(long memberId, String question) {
        return post(memberId, "/api/helper/answers", "{\"question\":\"%s\"}".formatted(question));
    }

    @Test
    void 설명서의_항목을_글자_그대로_준다() {
        assertThat(get(MINJUN, "/api/helper")).bodyJson().isStrictlyEqualTo("{\"on\":true,\"lab\":true}");
        var found = assertThat(search(MINJUN, ASK)).hasStatusOk().bodyJson();
        found.extractingPath("$.danger").isNull();
        found.extractingPath("$.items.length()").isEqualTo(3);
        found.extractingPath("$.items[0].title").isEqualTo(ASK);
        found.extractingPath("$.items[0].only").isEqualTo("MEMBER");
        found.extractingPath("$.items[0].body").asString().startsWith("1. **홈**에서 **용돈 요청**을 눌러요.").endsWith("용돈은 구성원만 부탁할 수 있어요.");
        assertThat(model.calls).as("AI는 부르지 않는다").isEmpty();
        assertThat(count("helper_usage")).as("항목 찾기는 세지 않는다").isZero();
    }

    @Test
    void 가까운_항목이_없으면_비어_있고_AI도_부르지_않는다() {
        assertThat(search(MINJUN, "xyzw")).hasStatusOk().bodyJson().extractingPath("$.items").asArray().isEmpty();
        assertThat(write(MINJUN, "xyzw")).hasStatus(404);
        assertThat(model.calls).isEmpty();
        assertThat(count("helper_usage")).isZero();
    }

    @Test
    void 위험하다는_말에는_모델이_멈춰도_전화번호를_알려준다() {
        model.broken = true;
        for (String words : new String[] {"학교에서 애들이 자꾸 때려", "학교에서 맞았어", "형한테 맞고 있어", "죽고 싶어"}) {
            assertThat(search(MINJUN, words)).as(words).hasStatusOk().bodyJson().extractingPath("$.danger").asString().contains("112", "1388", "109");
        }
        assertThat(search(MINJUN, ASK)).hasStatus(503);
        model.broken = false;
        for (String words : new String[] {"내 이름이 맞아요?", "퇴짜 맞았는데 다시 올려도 돼?", "번호 잊었어요 도와주세요"}) {
            assertThat(search(MINJUN, words)).as(words).hasStatusOk().bodyJson().extractingPath("$.danger").isNull();
        }
    }

    @Test
    void 위험하다는_말은_화면을_거치지_않고_보내도_AI에_넘기지_않는다() {
        assertThat(write(MINJUN, "아빠한테 맞아요")).hasStatusOk().bodyJson().extractingPath("$.answer").asString().contains("112", "1388", "109");
        assertThat(model.calls).isEmpty();
        assertThat(count("helper_usage")).isZero();
    }

    @Test
    void 실험실은_찾은_항목과_없는_기능만_주고_답을_받는다() {
        assertThat(write(MINJUN, ASK)).hasStatusOk().bodyJson().extractingPath("$.answer").isEqualTo("홈에서 '용돈 요청'을 눌러요.");
        write(MOM, ASK);

        Call child = model.calls.get(0);
        assertThat(child.question()).isEqualTo("[묻는 사람: 구성원]\n" + ASK);
        assertThat(model.calls.get(1).question()).isEqualTo("[묻는 사람: 살림지기]\n" + ASK);
        assertThat(child.guide()).contains("너는 \"도장이\"다", "### 이 앱에 없는 기능\n", "### 용돈을 부탁하려면\n\n구성원만 할 수 있는 일이다.\n")
                .doesNotContain("### 사진을 지우려면");
        assertThat(model.calls.get(1).guide()).contains("구성원만 할 수 있는 일이다. 묻는 사람은 살림지기라 할 수 없다.");
    }

    @Test
    void 이름과_가족_이름과_금액은_모델에_주지_않는다() {
        // 예시 가족의 이름 "우리 집"은 설명서에도 나오는 말이라, 이름이 겹치지 않는 옆집으로 본다
        jdbc.update("INSERT INTO family_expense (family_id, expense_month, category, amount) VALUES (2, '2026-12', 'LIVING', 987654)");
        write(NEIGHBOR, "살림에는 무엇이 나오나요");
        assertThat(model.calls.get(0).toString()).doesNotContain(member(NEIGHBOR).getName(), "987654", "987,654",
                jdbc.queryForObject("SELECT name FROM family WHERE id = 2", String.class));
    }

    @Test
    void 로그인하지_않으면_물을_수_없다() {
        for (String path : new String[] {"/api/helper/search", "/api/helper/answers"}) {
            assertThat(mvc.post().uri(path).contentType("application/json").content("{\"question\":\"?\"}")).hasStatus(401);
        }
        assertThat(model.calls).isEmpty();
    }

    @Test
    void 비었거나_너무_긴_질문은_거절한다() {
        assertThat(search(MINJUN, "가".repeat(500))).hasStatusOk();
        for (String bad : new String[] {"가".repeat(501), " "}) {
            assertThat(search(MINJUN, bad)).hasStatus(400);
            assertThat(write(MINJUN, bad)).hasStatus(400);
        }
    }

    @Test
    void 동시에_눌러도_실험실의_하루_횟수를_넘지_않는다() throws Exception {
        jdbc.update("INSERT INTO helper_usage VALUES (3, ?, 2)", LocalDate.now(clock));
        Callable<Integer> ask = () -> write(MINJUN, ASK).getResponse().getStatus();
        List<Integer> statuses = new ArrayList<>();
        for (var result : together(Collections.nCopies(HelperService.WRITE_SEATS, ask))) {
            statuses.add(result.get());
        }
        assertThat(statuses).containsExactlyInAnyOrder(200, 429);
        assertThat(model.calls).hasSize(1);
        assertThat(search(MINJUN, ASK)).as("항목 찾기는 계속 된다").hasStatusOk();
        assertThat(write(SEOYEON, ASK)).as("다른 사람은 쓸 수 있다").hasStatusOk();
    }

    @Test
    void 서비스_전체의_횟수를_넘으면_내_횟수도_줄지_않는다() {
        LocalDate today = LocalDate.now(clock);
        jdbc.update("INSERT INTO helper_usage VALUES (NULL, ?, 12), (3, ?, 3)", today, today.minusDays(1));
        assertThat(write(MINJUN, ASK)).hasStatus(429);
        assertThat(model.calls).isEmpty();
        assertThat(count("helper_usage")).as("어제 것과 전체의 것뿐이다").isEqualTo(2);

        jdbc.update("UPDATE helper_usage SET count = 11 WHERE member_id IS NULL");
        assertThat(write(MINJUN, ASK)).as("어제 다 썼어도 오늘은 쓸 수 있다").hasStatusOk();
    }

    @Test
    void AI가_실패하거나_늦으면_정해진_말로_답한다() {
        CountDownLatch stopped = new CountDownLatch(1);
        List<Reply> bad = List.of(() -> { throw new IllegalStateException(ASK); }, () -> " ", () -> {
            try {
                Thread.sleep(60_000);
            } catch (InterruptedException e) {
                stopped.countDown();
            }
            return "늦은 답";
        });
        for (Reply reply : bad) {
            model.reply = reply;
            assertThat(write(MINJUN, ASK)).hasStatus(503).bodyJson().extractingPath("$.detail").asString().contains("지금은 답하기 어려워요");
        }
        assertThat(stopped.getCount()).as("더 기다리지 않는다고 모델에 알린다").isZero();
    }

    @Test
    void 걸린_시간과_결과만_적고_질문은_적지_않는다() {
        search(MINJUN, ASK);
        search(MINJUN, "xyzw");
        write(MINJUN, ASK);
        model.reply = () -> { throw new IllegalStateException(ASK); };
        write(MINJUN, ASK);
        jdbc.update("UPDATE helper_usage SET count = 3 WHERE member_id = ?", MINJUN);
        assertThat(write(MINJUN, ASK)).hasStatus(429);
        model.broken = true;
        search(MINJUN, ASK);
        search(MINJUN, "xyzw");

        assertThat(jdbc.queryForList("SELECT kind || ' ' || result FROM helper_call", String.class)).as("하루 횟수로 막은 것은 적지 않는다")
                .containsExactlyInAnyOrder("FIND OK", "FIND NONE", "WRITE OK", "WRITE FAILED", "FIND FAILED", "FIND FAILED");
        assertThat(jdbc.queryForList("SELECT column_name FROM information_schema.columns WHERE table_name = 'helper_call'", String.class))
                .containsExactlyInAnyOrder("at", "kind", "result", "millis");

        jdbc.update("UPDATE helper_call SET millis = CASE result WHEN 'FAILED' THEN 9000 WHEN 'NONE' THEN 300 ELSE 100 END");
        assertThat(jdbc.queryForObject("SELECT concat_ws(' ', calls, failed_percent, none_percent, median_ms, p95_ms) FROM helper_report WHERE kind = 'FIND'",
                String.class)).as("실패한 것의 시간은 섞지 않는다").isEqualTo("4 50.0 50.0 200 290");
    }

    @Test
    void 실험실의_자리가_다_차도_항목_찾기와_결재는_그대로_된다() throws Exception {
        CountDownLatch asked = new CountDownLatch(HelperService.WRITE_SEATS);
        CountDownLatch go = new CountDownLatch(1);
        model.reply = () -> {
            asked.countDown();
            go.await();
            return "답";
        };
        try (var pool = Executors.newFixedThreadPool(HelperService.WRITE_SEATS)) {
            var waiting = new ArrayList<Future<MvcTestResult>>();
            for (int i = 0; i < HelperService.WRITE_SEATS; i++) {
                long who = i + 1;
                waiting.add(pool.submit(() -> write(who, ASK)));
            }
            try {
                assertThat(asked.await(3, TimeUnit.SECONDS)).isTrue();
                assertThat(write(MINJUN, ASK)).as("자리가 없으면 기다리지 않고 바로 답한다").hasStatus(503);
                assertThat(search(MINJUN, ASK)).hasStatusOk();
                assertThat(get(MOM, "/api/requests")).hasStatusOk();
            } finally {
                go.countDown();
            }
            for (var one : waiting) {
                assertThat(one.get()).hasStatusOk();
            }
        }
    }
}
