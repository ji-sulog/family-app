package com.family.app;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.family.app.member.LoginMember;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;
import com.family.app.request.AgendaSubmit;
import com.family.app.request.AllowanceSubmit;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** 실제 PostgreSQL에서 돌린다. 여러 트랜잭션을 확인해야 하므로 테스트에 @Transactional을 붙이지 않고 매번 비운다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {

    // db/local의 예시 가족
    protected static final long MOM = 1, DAD = 2, MINJUN = 3, SEOYEON = 4, NEIGHBOR = 5;

    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected MockMvcTester mvc;
    @Autowired
    private MemberRepository members;

    @BeforeEach
    void clean() {
        jdbc.execute("TRUNCATE letter, photo, memo, bulletin, family_request, allowance_entry, family_expense, spending_change, account, invitation, pin, family_closing, push_subscription, helper_usage, helper_call, spring_session CASCADE");
        jdbc.update("DELETE FROM member WHERE id > 5");
        jdbc.update("DELETE FROM family WHERE id > 2");
        jdbc.update("UPDATE member SET login_version = 0, visibility = CASE id WHEN 3 THEN 'FULL' WHEN 4 THEN 'SHARED_ONLY' END");
    }

    protected Member member(long id) {
        return members.findById(id).orElseThrow();
    }

    protected static AllowanceSubmit allowance(UUID key) {
        return new AllowanceSubmit(key, 3_000L, "미술 준비물", null, null);
    }

    protected static AgendaSubmit agenda(UUID key, Long... approverIds) {
        return new AgendaSubmit(key, "방학에 할머니 댁 가기", "일주일 다녀오자", Set.of(approverIds), false, null);
    }

    protected int count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    /** 로그인한 상태로 보낸다. 실제 로그인은 AuthTest에서 확인한다. */
    private static RequestPostProcessor as(long memberId) {
        return authentication(UsernamePasswordAuthenticationToken.authenticated(new LoginMember(memberId, 0, false), null, List.of()));
    }

    protected MvcTestResult get(long memberId, String uri) {
        return mvc.get().uri(uri).with(as(memberId)).exchange();
    }

    protected MvcTestResult post(long memberId, String uri, String json) {
        return mvc.post().uri(uri).with(as(memberId))
                .contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    protected MvcTestResult delete(long memberId, String uri) {
        return mvc.delete().uri(uri).with(as(memberId)).exchange();
    }

    protected MvcTestResult put(long memberId, String uri, String json) {
        return mvc.put().uri(uri).with(as(memberId))
                .contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    /** 두 작업을 동시에 출발시키고 끝날 때까지 기다린다. */
    protected static <T> List<Future<T>> together(Callable<T> first, Callable<T> second) throws Exception {
        return together(List.of(first, second));
    }

    protected static <T> List<Future<T>> together(List<Callable<T>> tasks) throws Exception {
        CountDownLatch ready = new CountDownLatch(tasks.size());
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(tasks.size())) {
            List<Future<T>> results = tasks.stream().map(task -> pool.submit(() -> {
                ready.countDown();
                start.await();
                return task.call();
            })).toList();
            ready.await();
            start.countDown();
            pool.shutdown();
            if (!pool.awaitTermination(30, TimeUnit.SECONDS)) {
                pool.shutdownNow();
                throw new IllegalStateException("30초 안에 끝나지 않았다");
            }
            return results;
        }
    }
}
