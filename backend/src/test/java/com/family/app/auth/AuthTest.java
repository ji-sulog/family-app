package com.family.app.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Base64;
import java.util.List;

import com.family.app.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.MediaType;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import jakarta.servlet.http.Cookie;

/** 실제 세션 쿠키로 확인한다. */
class AuthTest extends IntegrationTest {

    private static final String PASSWORD = "right-pass1", PIN = "2580";

    @Autowired
    private SessionRepository<?> sessions;

    @Test
    void 로그인하지_않으면_아무것도_볼_수_없다() {
        for (String uri : List.of("/api/me", "/api/members", "/api/requests", "/api/spending/2026-12")) {
            assertThat(mvc.get().uri(uri)).hasStatus(401);
        }
        // 예전 임시 헤더는 더 이상 통하지 않는다
        assertThat(mvc.get().uri("/api/me").header("X-Member-Id", MOM)).hasStatus(401);
    }

    @Test
    void 가족을_만들면_첫_부모로_로그인된다() {
        Cookie session = createFamily("mom_new");

        assertThat(me(session)).hasStatusOk().bodyJson().extractingPath("$.familyName").isEqualTo("새 가족");
        assertThat(me(session)).bodyJson().extractingPath("$.role").isEqualTo("PARENT");
        String hash = jdbc.queryForObject("SELECT password_hash FROM account", String.class);
        assertThat(hash).startsWith("$2").doesNotContain(PASSWORD);
    }

    @Test
    void 초대_링크는_보기만_해서는_쓰이지_않고_정해진_사람으로_한_번만_시작한다() {
        Cookie mom = createFamily("mom_new");
        long child = registerChild(mom);
        String token = invite(mom, child);
        assertThat(jdbc.queryForObject("SELECT code_hash FROM invitation", String.class)).isNotEqualTo(token);

        // 메신저가 미리보기로 열어봐도 괜찮아야 한다
        assertThat(open(token)).hasStatusOk().bodyJson().extractingPath("$.name").isEqualTo("새 아이");
        assertThat(open(token)).bodyJson().extractingPath("$.familyName").isEqualTo("새 가족");
        assertThat(joinedAt(mom, child)).isNull();

        MvcTestResult joined = join(token);
        assertThat(joined).hasStatus(204);
        assertThat(me(session(joined))).bodyJson().extractingPath("$.id").asNumber().isEqualTo((int) child);
        assertThat(joinedAt(mom, child)).isNotNull();

        assertThat(open(token)).hasStatus(400);
        assertThat(join(token)).hasStatus(400);
    }

    @Test
    void 같은_링크로_동시에_시작해도_한_명만_들어온다() throws Exception {
        Cookie mom = createFamily("mom_new");
        String token = invite(mom, registerChild(mom));

        var results = together(() -> join(token), () -> join(token));

        assertThat(List.of(results.get(0).get().getResponse().getStatus(), results.get(1).get().getResponse().getStatus()))
                .containsExactlyInAnyOrder(204, 400);
    }

    @Test
    void 기간이_지났거나_다시_만들기_전의_링크는_쓸_수_없다() {
        Cookie mom = createFamily("mom_new");
        long child = registerChild(mom);
        String old = invite(mom, child);
        String fresh = invite(mom, child);
        assertThat(join(old)).hasStatus(400);

        jdbc.update("UPDATE invitation SET expires_at = now() - interval '1 minute'");
        assertThat(open(fresh)).hasStatus(400);
        assertThat(join(fresh)).hasStatus(400);
    }

    @Test
    void 링크를_다시_만들면_그_사람의_로그인만_모두_끊긴다() {
        Cookie mom = createFamily("mom_new");
        long child = registerChild(mom);
        Cookie phone = session(join(invite(mom, child)));
        assertThat(me(phone)).hasStatusOk();

        leaveFor(phone, 6);
        assertThat(me(phone)).hasStatus(423);
        String token = invite(mom, child);
        // 잠긴 기기도 번호를 묻지 않고 로그아웃된 것으로 답한다
        assertThat(me(phone)).hasStatus(401);
        assertThat(unlock(phone, PIN)).hasStatus(401);
        assertThat(me(mom)).hasStatusOk();
        assertThat(me(session(join(token)))).hasStatusOk();
    }

    @Test
    void 링크를_새로_만드는_것과_옛_링크로_들어오는_것이_겹쳐도_옛_로그인은_남지_않는다() throws Exception {
        Cookie mom = createFamily("mom_new");
        long child = registerChild(mom);
        String old = invite(mom, child);

        var results = together(() -> join(old), () -> mvc.post().uri("/api/members/" + child + "/invitation").cookie(mom).exchange());

        MvcTestResult entered = results.get(0).get();
        assertThat(results.get(1).get()).hasStatusOk();
        if (entered.getResponse().getStatus() == 204) {
            assertThat(me(session(entered))).hasStatus(401);
        }
        String fresh = JsonPath.read(body(results.get(1).get()), "$.token");
        assertThat(join(fresh)).hasStatus(204);
    }

    @Test
    void 초대는_부모가_우리_가족의_다른_사람에게만_한다() {
        long child = registerChild(createFamily("mom_new"));

        assertThat(post(MOM, "/api/members/" + child + "/invitation", "")).hasStatus(404);
        assertThat(post(MOM, "/api/members/" + MOM + "/invitation", "")).hasStatus(400);
        assertThat(post(MINJUN, "/api/members/" + SEOYEON + "/invitation", "")).hasStatus(403);
        assertThat(count("invitation")).isZero();
    }

    @Test
    void 들어온_때는_부모에게만_알려준다() {
        assertThat(get(MOM, "/api/members")).bodyJson().extractingPath("$[2].joinedAt").isNotNull();
        assertThat(get(MINJUN, "/api/members")).bodyJson().extractingPath("$[0].joinedAt").isNull();
    }

    @Test
    void 자리를_비우면_번호를_넣을_때까지_아무것도_볼_수_없다() {
        Cookie mom = createFamily("mom_new");
        leaveFor(mom, 4);
        assertThat(me(mom)).hasStatusOk();

        leaveFor(mom, 6);
        assertThat(me(mom)).hasStatus(423);
        assertThat(mvc.get().uri("/api/requests").cookie(mom)).hasStatus(423);
        assertThat(mvc.post().uri("/api/members/1/invitation").cookie(mom)).hasStatus(423);

        assertThat(detail(unlock(mom, "0000"))).contains("4번");
        assertThat(me(mom)).hasStatus(423);
        assertThat(unlock(mom, PIN)).hasStatus(204);
        assertThat(me(mom)).hasStatusOk();
        assertThat(jdbc.queryForObject("SELECT pin_hash FROM pin", String.class)).startsWith("$2");
        assertThat(jdbc.queryForObject("SELECT failed_count FROM pin", Integer.class)).isZero();
    }

    @Test
    void 번호를_다섯_번_틀리면_모든_기기에서_로그아웃된다() {
        Cookie first = createFamily("mom_new");
        Cookie second = session(login("mom_new", PASSWORD));
        for (int i = 0; i < 4; i++) {
            assertThat(unlock(first, "0000")).hasStatus(400);
        }
        assertThat(unlock(first, "0000")).hasStatus(401);

        assertThat(unlock(first, PIN)).hasStatus(401);
        assertThat(me(second)).hasStatus(401);
        assertThat(me(session(login("mom_new", PASSWORD)))).hasStatusOk();
    }

    @Test
    void 번호를_동시에_많이_넣어도_다섯_번까지만_비교한다() throws Exception {
        Cookie mom = createFamily("mom_new");
        jdbc.update("UPDATE pin SET failed_count = 4");

        var results = together(() -> unlock(mom, "0000"), () -> unlock(mom, "1111"));

        assertThat(results.get(0).get()).hasStatus(401);
        assertThat(results.get(1).get()).hasStatus(401);
        assertThat(jdbc.queryForObject("SELECT failed_count FROM pin", Integer.class)).isEqualTo(5);
    }

    @Test
    void 쉬운_번호로는_링크를_쓰지_않고_다시_정하게_한다() {
        Cookie mom = createFamily("mom_new");
        String token = invite(mom, registerChild(mom));
        for (String pin : List.of("0000", "1234", "123", "12345", "12a4", "")) {
            assertThat(join(token, pin)).hasStatus(400);
        }
        assertThat(join(token)).hasStatus(204);
    }

    @Test
    void 같은_아이디로_동시에_가입하면_하나만_되고_가족도_하나만_생긴다() throws Exception {
        var results = together(() -> signUp("same_id"), () -> signUp("same_id"));

        assertThat(List.of(results.get(0).get().getResponse().getStatus(), results.get(1).get().getResponse().getStatus()))
                .containsExactlyInAnyOrder(204, 409);
        assertThat(count("family")).isEqualTo(3);
        assertThat(count("member")).isEqualTo(6);
    }

    @Test
    void 다섯_번_틀리면_맞는_비밀번호도_잠시_받지_않는다() {
        createFamily("mom_new");
        for (int i = 0; i < 5; i++) {
            assertThat(login("mom_new", "wrong-pass")).hasStatus(401);
        }
        assertThat(login("mom_new", PASSWORD)).hasStatus(429);

        jdbc.update("UPDATE account SET locked_until = now() - interval '1 second'");
        assertThat(login("mom_new", PASSWORD)).hasStatus(204);
    }

    @Test
    void 없는_아이디와_틀린_비밀번호는_같은_답을_준다() {
        createFamily("mom_new");
        MvcTestResult unknown = login("nobody_here", PASSWORD);
        MvcTestResult wrong = login("mom_new", "wrong-pass");

        assertThat(unknown).hasStatus(401);
        assertThat(wrong).hasStatus(401);
        assertThat(detail(unknown)).isEqualTo(detail(wrong));
    }

    @Test
    void 로그인하면_세션_번호가_바뀌고_로그아웃하면_끊긴다() {
        Cookie first = createFamily("mom_new");
        MvcTestResult again = mvc.post().uri("/api/auth/login").cookie(first).contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"mom_new\",\"password\":\"%s\",\"pin\":\"%s\"}".formatted(PASSWORD, PIN)).exchange();
        Cookie second = session(again);
        assertThat(second.getValue()).isNotEqualTo(first.getValue());
        assertThat(me(first)).hasStatus(401);

        assertThat(mvc.post().uri("/api/auth/logout").cookie(second)).hasStatus(204);
        assertThat(me(second)).hasStatus(401);
    }

    @Test
    void 아직_가입하지_않은_사람은_의제_결정자로_고를_수_없다() {
        Cookie mom = createFamily("mom_new");
        long child = registerChild(mom);
        MvcTestResult result = mvc.post().uri("/api/requests/agenda").cookie(mom).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"idempotencyKey":"%s","title":"여행","reason":"가자","approverIds":[%d]}
                        """.formatted(java.util.UUID.randomUUID(), child)).exchange();
        assertThat(result).hasStatus(400);
        assertThat(count("family_request")).isZero();
    }

    @Test
    void 잘못_등록한_사람만_지울_수_있다() {
        Cookie mom = createFamily("mom_new");
        long child = registerChild(mom);
        assertThat(mvc.delete().uri("/api/members/" + MINJUN).cookie(mom)).hasStatus(404);
        assertThat(mvc.delete().uri("/api/members/" + child).cookie(mom)).hasStatusOk();
        long me = ((Number) JsonPath.read(body(me(mom)), "$.id")).longValue();
        assertThat(mvc.delete().uri("/api/members/" + me).cookie(mom)).hasStatus(409);
    }

    @Test
    void 자녀는_가족을_등록할_수_없고_자녀_등록에는_생년월일이_필요하다() {
        assertThat(post(MINJUN, "/api/members", "{\"name\":\"동생\",\"role\":\"CHILD\",\"birthDate\":\"2020-01-01\"}")).hasStatus(403);
        assertThat(post(MOM, "/api/members", "{\"name\":\"동생\",\"role\":\"CHILD\"}")).hasStatus(400);
        assertThat(post(MOM, "/api/members", "{\"name\":\"동생\",\"role\":\"CHILD\",\"birthDate\":\"2999-01-01\"}")).hasStatus(400);
    }

    @Test
    void 허용한_웹_주소에서만_쿠키와_함께_부를_수_있다() {
        assertThat(preflight("http://localhost:8081")).hasStatusOk()
                .hasHeader("Access-Control-Allow-Origin", "http://localhost:8081")
                .hasHeader("Access-Control-Allow-Credentials", "true");
        assertThat(preflight("http://evil.example")).hasStatus(403);
    }

    @Test
    void 비밀번호_없는_로그인은_local이_아니면_없다() {
        ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(LocalLoginController.class);
        runner.run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(LocalLoginController.class));
        // local에서는 등록을 시도한다. 필요한 빈이 없어 실패하는 것으로 위 확인이 헛돌지 않는지 본다
        runner.withPropertyValues("spring.profiles.active=local").run(context -> assertThat(context).hasFailed());
    }

    @Test
    void 개발용_로그인은_예시_가족으로만_들어간다() {
        MvcTestResult result = mvc.post().uri("/api/local/login/" + MINJUN).exchange();
        assertThat(result).hasStatus(204);
        assertThat(me(session(result))).bodyJson().extractingPath("$.name").isEqualTo("민준");
        assertThat(mvc.post().uri("/api/local/login/" + NEIGHBOR)).hasStatus(404);
    }

    private MvcTestResult signUp(String loginId) {
        return json("/api/auth/families", "{\"familyName\":\"새 가족\",\"name\":\"새 엄마\",\"loginId\":\"%s\",\"password\":\"%s\",\"pin\":\"%s\"}"
                .formatted(loginId, PASSWORD, PIN));
    }

    private Cookie createFamily(String loginId) {
        MvcTestResult result = signUp(loginId);
        assertThat(result).hasStatus(204);
        return session(result);
    }

    private long registerChild(Cookie parent) {
        MvcTestResult result = mvc.post().uri("/api/members").cookie(parent).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"새 아이\",\"role\":\"CHILD\",\"birthDate\":\"2016-03-01\"}").exchange();
        assertThat(result).hasStatusOk();
        List<Integer> ids = JsonPath.read(body(result), "$[?(@.role == 'CHILD')].id");
        return ids.getFirst();
    }

    private String invite(Cookie parent, long memberId) {
        MvcTestResult result = mvc.post().uri("/api/members/" + memberId + "/invitation").cookie(parent).exchange();
        assertThat(result).hasStatusOk();
        return JsonPath.read(body(result), "$.token");
    }

    private MvcTestResult open(String token) {
        return json("/api/auth/invitation", "{\"token\":\"%s\"}".formatted(token));
    }

    private MvcTestResult join(String token) {
        return join(token, PIN);
    }

    private MvcTestResult join(String token, String pin) {
        return json("/api/auth/join", "{\"token\":\"%s\",\"pin\":\"%s\"}".formatted(token, pin));
    }

    private MvcTestResult login(String loginId, String password) {
        return json("/api/auth/login", "{\"loginId\":\"%s\",\"password\":\"%s\",\"pin\":\"%s\"}".formatted(loginId, password, PIN));
    }

    private MvcTestResult unlock(Cookie session, String pin) {
        return mvc.post().uri("/api/auth/unlock").cookie(session).contentType(MediaType.APPLICATION_JSON)
                .content("{\"pin\":\"%s\"}".formatted(pin)).exchange();
    }

    /** 이 세션이 마지막으로 요청한 때를 몇 분 전으로 돌린다. */
    private void leaveFor(Cookie cookie, int minutes) {
        String id = new String(Base64.getDecoder().decode(cookie.getValue()));
        saveLastSeen(sessions, id, System.currentTimeMillis() - Duration.ofMinutes(minutes).toMillis());
    }

    private static <S extends Session> void saveLastSeen(SessionRepository<S> sessions, String id, long lastSeen) {
        S session = sessions.findById(id);
        session.setAttribute(PinLock.LAST_SEEN, lastSeen);
        sessions.save(session);
    }

    private Object joinedAt(Cookie parent, long memberId) {
        List<Object> found = JsonPath.read(body(mvc.get().uri("/api/members").cookie(parent).exchange()),
                "$[?(@.id == " + memberId + ")].joinedAt");
        return found.getFirst();
    }

    private MvcTestResult me(Cookie session) {
        return mvc.get().uri("/api/me").cookie(session).exchange();
    }

    private MvcTestResult json(String uri, String body) {
        return mvc.post().uri(uri).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private MvcTestResult preflight(String origin) {
        return mvc.options().uri("/api/requests").header("Origin", origin)
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type").exchange();
    }

    private static Cookie session(MvcTestResult result) {
        return result.getResponse().getCookie("SESSION");
    }

    private static String detail(MvcTestResult result) {
        return JsonPath.read(body(result), "$.detail");
    }

    private static String body(MvcTestResult result) {
        try {
            return result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
