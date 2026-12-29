package com.family.app.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.family.app.IntegrationTest;
import com.family.app.member.FamilyClosing;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;

import jakarta.servlet.http.Cookie;

/** 직접 가입한 가족과 섞여 있을 때도 보려고 로컬의 예시 가족(MOM, MINJUN)도 함께 넣는다. */
@ActiveProfiles("demo")
@TestPropertySource(properties = "spring.flyway.locations=classpath:db/migration,classpath:db/local,classpath:db/demo")
class DemoTest extends IntegrationTest {

    @Autowired
    DemoFamilies demo;
    @Autowired
    FamilyClosing closing;

    /** 둘러보기를 누르고, 새 가족의 엄마로 들어간다. */
    private Cookie start() {
        var result = mvc.post().uri("/api/demo/families").exchange();
        assertThat(result).hasStatus(204);
        return result.getResponse().getCookie("SESSION");
    }

    private long newest(String name) {
        return jdbc.queryForObject("SELECT max(id) FROM member WHERE name = ?", Long.class, name);
    }

    @Test
    void 누를_때마다_나만의_가족이_생기고_다른_사람의_것은_보이지_않는다() {
        Cookie first = start();
        long firstMom = newest("엄마");
        start();
        long secondMom = newest("엄마");

        assertThat(secondMom).isNotEqualTo(firstMom);
        assertThat(mvc.get().uri("/api/me").cookie(first)).hasStatusOk().bodyJson().extractingPath("$.name").isEqualTo("엄마");
        assertThat(get(firstMom, "/api/members")).bodyJson().extractingPath("$[*].name").asArray().containsExactly("엄마", "아빠", "민준", "서연");
        long others = jdbc.queryForObject("SELECT max(request_id) FROM request_approver WHERE member_id = ?", Long.class, secondMom);
        assertThat(get(firstMom, "/api/requests/" + others)).hasStatus(404);
        assertThat(get(secondMom, "/api/requests/" + others)).hasStatusOk();
    }

    @Test
    void 예시_요청을_진짜처럼_결정할_수_있다() {
        start();
        long mom = newest("엄마"), minjun = newest("민준");
        long waiting = jdbc.queryForObject("SELECT id FROM family_request WHERE requester_id = ? AND status = 'PENDING'", Long.class, minjun);
        long agenda = jdbc.queryForObject("SELECT max(id) FROM family_request WHERE type = 'AGENDA'", Long.class);
        for (long id : List.of(waiting, agenda)) {
            assertThat(post(mom, "/api/requests/" + id + "/decision", "{\"decision\":\"APPROVED\"}")).hasStatusOk().bodyJson().extractingPath("$.status").isEqualTo("APPROVED");
        }
        assertThat(jdbc.queryForObject("SELECT sum(amount) FROM allowance_entry WHERE member_id = ?", Long.class, minjun)).isEqualTo(80_000);
        for (String path : new String[] {"/api/letters?box=RECEIVED", "/api/bulletins/now", "/api/family/closing"}) {
            assertThat(get(mom, path)).as(path).hasStatusOk();
        }
    }

    @Test
    void 우리_예시_가족끼리만_바꿀_수_있다() {
        start();
        long neighbor = newest("민준");
        Cookie mine = start();
        long minjun = newest("민준");

        for (long outsider : new long[] {neighbor, MINJUN}) {
            assertThat(mvc.post().uri("/api/demo/login/" + outsider).cookie(mine)).hasStatus(404);
        }
        var switched = mvc.post().uri("/api/demo/login/" + minjun).cookie(mine).exchange();
        assertThat(switched).hasStatus(204);
        assertThat(mvc.get().uri("/api/me").cookie(switched.getResponse().getCookie("SESSION"))).bodyJson().extractingPath("$.id").isEqualTo((int) minjun);
    }

    @Test
    void 직접_가입한_가족은_비밀번호_없이_바꿀_수_없다() {
        assertThat(get(MOM, "/api/demo/members")).hasStatusOk().bodyJson().isStrictlyEqualTo("[]");
        assertThat(post(MOM, "/api/demo/login/" + DAD, "")).hasStatus(404);
        assertThat(mvc.post().uri("/api/demo/login/" + DAD)).as("로그인하지 않았을 때").hasStatus(401);
    }

    @Test
    void 하루가_지난_예시_가족만_지운다() {
        start();
        long old = newest("엄마");
        jdbc.update("UPDATE demo_family SET created_at = created_at - interval '1 day'");
        start();
        long fresh = newest("엄마");
        demo.expire();
        ReflectionTestUtils.invokeMethod(AopTestUtils.<FamilyClosing>getTargetObject(closing), "deleteDue");

        assertThat(jdbc.queryForList("SELECT id FROM member WHERE name = '엄마' ORDER BY id", Long.class)).containsExactly(MOM, fresh);
        assertThat(count("demo_family")).isEqualTo(1);
        assertThat(get(old, "/api/me")).hasStatus(401);
    }

    @Test
    void 너무_많으면_더_만들지_않는다() {
        jdbc.update("WITH made AS (INSERT INTO family (name) SELECT '집' FROM generate_series(1, ?) RETURNING id) INSERT INTO demo_family SELECT id, now() FROM made", DemoFamilies.MOST);
        assertThat(mvc.post().uri("/api/demo/families")).hasStatus(429);
    }
}
