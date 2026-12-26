package com.family.app.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

import com.family.app.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.RepeatedTest;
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
        // 거절할 때마다 180일짜리 빈 세션이 쌓이면 누구나 DB를 채울 수 있다
        assertThat(mvc.get().uri("/api/admin/families")).hasStatus(401);
        assertThat(count("spring_session")).isZero();
    }

    @Test
    void 가족을_만들면_첫_살림지기로_로그인된다() {
        Cookie session = createFamily("mom_new");

        assertThat(me(session)).hasStatusOk().bodyJson().extractingPath("$.familyName").isEqualTo("새 가족");
        assertThat(me(session)).bodyJson().extractingPath("$.role").isEqualTo("KEEPER");
        assertThat(me(session)).bodyJson().extractingPath("$.hasPassword").isEqualTo(true);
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
        assertThat(me(session(joined))).bodyJson().extractingPath("$.hasPassword").isEqualTo(false);
        assertThat(joinedAt(mom, child)).isNotNull();

        assertThat(open(token)).hasStatus(400);
        assertThat(join(token)).hasStatus(400);
    }

    /** 살림지기가 구성원의 새 링크를 직접 열면 그 구성원이 되어 편지도 읽는다. 막을 수는 없어서 본인이 알 수 있게 한다. */
    @Test
    void 링크를_열면_그_자리에_마지막으로_들어온_때를_알려준다() {
        Cookie mom = createFamily("mom_new");
        long child = registerChild(mom);
        String first = invite(mom, child);
        assertThat(open(first)).bodyJson().extractingPath("$.lastJoinedAt").isNull();
        join(first);

        assertThat(open(invite(mom, child))).bodyJson().extractingPath("$.lastJoinedAt").isEqualTo(joinedAt(mom, child));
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
    void 쓸_수_있는_링크가_있으면_누가_만들었는지_알려주고_그대로_둔다() {
        Cookie mom = createFamily("mom_new");
        long child = registerChild(mom);
        long dad = registerDad(mom);
        Cookie dadPhone = session(join(invite(mom, dad)));
        String moms = invite(mom, child);

        MvcTestResult refused = requestInvitation(dadPhone, child);
        assertThat(refused).hasStatus(409);
        assertThat(detail(refused)).contains("새 엄마 · ").contains("에 만듦");
        assertThat(open(moms)).hasStatusOk();

        jdbc.update("UPDATE invitation SET expires_at = now() - interval '1 minute'");
        assertThat(requestInvitation(dadPhone, child)).hasStatusOk();
    }

    @RepeatedTest(5)
    void 살림지기_둘이_동시에_링크를_만들면_먼저_만든_링크가_살아남는다() throws Exception {
        Cookie mom = createFamily("mom_new");
        long child = registerChild(mom);
        long dad = registerDad(mom);
        Cookie dadPhone = session(join(invite(mom, dad)));

        var results = together(() -> requestInvitation(mom, child), () -> requestInvitation(dadPhone, child));

        assertThat(List.of(status(results.get(0).get()), status(results.get(1).get()))).containsExactlyInAnyOrder(200, 409);
        MvcTestResult made = status(results.get(0).get()) == 200 ? results.get(0).get() : results.get(1).get();
        assertThat(join(JsonPath.read(body(made), "$.token"))).hasStatus(204);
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

        var results = together(() -> join(old), () -> mvc.post().uri("/api/members/" + child + "/invitation?replace=true").cookie(mom).exchange());

        MvcTestResult entered = results.get(0).get();
        assertThat(results.get(1).get()).hasStatusOk();
        if (entered.getResponse().getStatus() == 204) {
            assertThat(me(session(entered))).hasStatus(401);
        }
        String fresh = JsonPath.read(body(results.get(1).get()), "$.token");
        assertThat(join(fresh)).hasStatus(204);
    }

    @Test
    void 초대는_살림지기가_우리_가족의_다른_사람에게만_한다() {
        long child = registerChild(createFamily("mom_new"));

        assertThat(post(MOM, "/api/members/" + child + "/invitation", "")).hasStatus(404);
        assertThat(post(MOM, "/api/members/" + MOM + "/invitation", "")).hasStatus(400);
        assertThat(post(MINJUN, "/api/members/" + SEOYEON + "/invitation", "")).hasStatus(403);
        assertThat(count("invitation")).isZero();
    }

    @Test
    void 들어온_때는_살림지기에게만_알려준다() {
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
    void 번호를_잊었을_때_아이디로_돌아올_수_있는지_잠긴_채로도_알려준다() {
        Cookie mom = createFamily("mom_new");
        Cookie child = session(join(invite(mom, registerChild(mom))));
        leaveFor(mom, 6);
        leaveFor(child, 6);

        assertThat(wayBack(mom)).bodyJson().extractingPath("$.hasPassword").isEqualTo(true);
        assertThat(wayBack(child)).bodyJson().extractingPath("$.hasPassword").isEqualTo(false);
        assertThat(me(child)).hasStatus(423);
        assertThat(mvc.get().uri("/api/auth/way-back")).hasStatus(401);
    }

    private MvcTestResult wayBack(Cookie phone) {
        return mvc.get().uri("/api/auth/way-back").cookie(phone).exchange();
    }

    @Test
    void 번호를_다섯_번_틀리면_모든_기기에서_로그아웃된다() {
        Cookie first = createFamily("mom_new");
        Cookie second = session(login("mom_new", PASSWORD));
        String linkForDad = invite(second, registerDad(second));
        for (int i = 0; i < 4; i++) {
            assertThat(unlock(first, "0000")).hasStatus(400);
        }
        assertThat(unlock(first, "0000")).hasStatus(401);

        assertThat(join(linkForDad)).hasStatus(400);
        assertThat(unlock(first, PIN)).hasStatus(401);
        assertThat(me(second)).hasStatus(401);
        assertThat(me(session(login("mom_new", PASSWORD)))).hasStatusOk();
    }

    @Test
    void 번호를_동시에_많이_넣어도_다섯_번까지만_비교한다() throws Exception {
        Cookie mom = createFamily("mom_new");

        List<Integer> answers = statuses(30, i -> unlock(mom, "9%03d".formatted(i)));

        // 400은 "번호가 달라요"이고, 다섯 번째부터는 모두 로그아웃이다
        assertThat(answers).isSubsetOf(400, 401);
        assertThat(answers.stream().filter(s -> s == 400).count()).isLessThanOrEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT failed_count FROM pin", Integer.class)).isEqualTo(5);
        assertThat(me(mom)).hasStatus(401);
    }

    @Test
    void 주인이_자기_폰을_열어도_다른_기기에서_틀린_횟수는_돌아오지_않는다() {
        Cookie lost = createFamily("mom_new");
        Cookie phone = session(login("mom_new", PASSWORD));
        for (int i = 0; i < 3; i++) {
            assertThat(unlock(lost, "0000")).hasStatus(400);
        }
        // 주인도 한 번 틀렸다가 맞힌다. 돌려받는 것은 자기가 쓴 두 번뿐이다
        assertThat(unlock(phone, "0000")).hasStatus(400);
        assertThat(unlock(phone, PIN)).hasStatus(204);
        assertThat(jdbc.queryForObject("SELECT failed_count FROM pin", Integer.class)).isEqualTo(3);

        assertThat(unlock(lost, "0000")).hasStatus(400);
        assertThat(unlock(lost, "0000")).hasStatus(401);
        assertThat(unlock(lost, PIN)).hasStatus(401);
    }

    @Test
    void 비밀번호를_동시에_많이_넣어도_다섯_번까지만_비교한다() throws Exception {
        createFamily("mom_new");

        List<Integer> answers = statuses(30, i -> login("mom_new", "wrong-pass" + i));

        assertThat(answers).containsOnly(401, 429);
        assertThat(answers.stream().filter(s -> s == 401).count()).isEqualTo(5);
        assertThat(login("mom_new", PASSWORD)).hasStatus(429);
    }

    @Test
    void 로그아웃시킨_살림지기가_만들어_둔_링크도_함께_못_쓰게_된다() {
        Cookie mom = createFamily("mom_new");
        long child = registerChild(mom);
        long dad = registerDad(mom);
        Cookie dadPhone = session(join(invite(mom, dad)));
        String linkForMom = invite(dadPhone, idOf(mom));
        String linkForChild = invite(dadPhone, child);
        assertThat(me(mom)).hasStatus(401);

        Cookie momAgain = session(login("mom_new", PASSWORD));
        String linkForDad = invite(momAgain, dad);

        assertThat(join(linkForMom)).hasStatus(400);
        assertThat(join(linkForChild)).hasStatus(400);
        assertThat(join(linkForDad)).hasStatus(204);
    }

    @RepeatedTest(5)
    void 살림지기_둘이_동시에_서로를_로그아웃시키면_한_명만_성공한다() throws Exception {
        Cookie mom = createFamily("mom_new");
        long dad = registerDad(mom);
        long momId = idOf(mom);
        Cookie dadPhone = session(join(invite(mom, dad)));

        var results = together(() -> requestInvitation(mom, dad), () -> requestInvitation(dadPhone, momId));

        assertThat(List.of(status(results.get(0).get()), status(results.get(1).get()))).containsExactlyInAnyOrder(200, 401);
        assertThat(count("invitation")).isEqualTo(1);
    }

    @RepeatedTest(5)
    void 등록을_지우는_것과_링크로_들어오는_것이_겹쳐도_하나만_된다() throws Exception {
        Cookie mom = createFamily("mom_new");
        long child = registerChild(mom);
        String token = invite(mom, child);

        var results = together(() -> join(token), () -> mvc.delete().uri("/api/members/" + child).cookie(mom).exchange());

        assertThat(List.of(status(results.get(0).get()), status(results.get(1).get()))).isIn(List.of(204, 409), List.of(400, 200));
    }

    @Test
    void 다른_탭에서_사람이_바뀌었으면_앞사람_화면의_요청을_받지_않는다() {
        Cookie mom = createFamily("mom_new");
        long momId = idOf(mom);
        assertThat(mvc.get().uri("/api/me").cookie(mom).header("X-Acting-As", momId)).hasStatusOk();
        assertThat(mvc.get().uri("/api/requests").cookie(mom).header("X-Acting-As", MOM)).hasStatus(412);
        assertThat(mvc.post().uri("/api/members").cookie(mom).header("X-Acting-As", MOM).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"동생\",\"role\":\"KEEPER\"}")).hasStatus(412);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM member WHERE id > 5", Integer.class)).isEqualTo(1);
    }

    @Test
    void 저장할_수_없는_글자나_이상한_주소에는_우리말로_400을_답한다() {
        MvcTestResult nul = json("/api/auth/families", "{\"familyName\":\"새\\u0000\",\"name\":\"엄마\",\"loginId\":\"fresh_id\",\"password\":\"%s\",\"pin\":\"%s\"}"
                .formatted(PASSWORD, PIN));
        assertThat(nul).hasStatus(400);
        assertThat(detail(nul)).isEqualTo("입력한 내용을 확인해주세요.");
        MvcTestResult notNumber = get(MOM, "/api/requests/abc");
        assertThat(notNumber).hasStatus(400);
        assertThat(detail(notNumber)).isEqualTo("입력한 내용을 확인해주세요.");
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
    void 비밀번호를_바꾸면_이_기기만_남고_새_비밀번호로만_들어온다() {
        Cookie phone = createFamily("mom_new");
        Cookie laptop = session(login("mom_new", PASSWORD));
        // 남이 엄마의 기기를 잡고 아빠의 링크를 만들어 두었다
        String linkForDad = invite(laptop, registerDad(laptop));

        assertThat(changePassword(phone, "\"wrong-pass\"", "brand-new1")).hasStatus(400);
        assertThat(changePassword(phone, "null", "brand-new1")).hasStatus(400);
        assertThat(changePassword(phone, "\"" + PASSWORD + "\"", "짧다")).hasStatus(400);
        assertThat(me(laptop)).hasStatusOk();

        MvcTestResult changed = changePassword(phone, "\"" + PASSWORD + "\"", "brand-new1");
        assertThat(changed).hasStatus(204);
        assertThat(me(session(changed))).hasStatusOk();
        assertThat(me(phone)).hasStatus(401);
        assertThat(me(laptop)).hasStatus(401);
        assertThat(join(linkForDad)).hasStatus(400);
        assertThat(login("mom_new", PASSWORD)).hasStatus(401);
        assertThat(login("mom_new", "brand-new1")).hasStatus(204);
    }

    @Test
    void 비밀번호를_바꿀_때도_다섯_번까지만_비교한다() {
        Cookie phone = createFamily("mom_new");
        for (int i = 0; i < 5; i++) {
            assertThat(changePassword(phone, "\"wrong-pass\"", "brand-new1")).hasStatus(400);
        }
        assertThat(changePassword(phone, "\"" + PASSWORD + "\"", "brand-new1")).hasStatus(429);
    }

    @Test
    void 비밀번호까지_잊은_살림지기는_새_링크로_들어와_잠깐_동안_새로_정할_수_있다() {
        Cookie mom = createFamily("mom_new");
        Cookie dad = session(join(invite(mom, registerDad(mom))));

        Cookie back = session(join(invite(dad, idOf(mom))));
        assertThat(password(back)).bodyJson().extractingPath("$.needsCurrent").isEqualTo(false);
        assertThat(password(back)).bodyJson().extractingPath("$.loginId").isEqualTo("mom_new");
        MvcTestResult changed = changePassword(back, "null", "brand-new1");
        assertThat(changed).hasStatus(204);
        assertThat(login("mom_new", "brand-new1")).hasStatus(204);

        // 새로 정하고 나면 다시 지금 비밀번호를 묻는다
        assertThat(password(session(changed))).bodyJson().extractingPath("$.needsCurrent").isEqualTo(true);
        assertThat(changePassword(session(changed), "null", "one-more-1")).hasStatus(400);
    }

    @Test
    void 링크로_들어온_지_오래됐으면_지금_비밀번호를_묻는다() {
        Cookie mom = createFamily("mom_new");
        Cookie dad = session(join(invite(mom, registerDad(mom))));
        Cookie back = session(join(invite(dad, idOf(mom))));
        set(back, AuthController.JOINED_AT, 11);

        assertThat(password(back)).bodyJson().extractingPath("$.needsCurrent").isEqualTo(true);
        assertThat(changePassword(back, "null", "brand-new1")).hasStatus(400);
    }

    @Test
    void 비밀번호가_없는_사람은_만들_수_없고_잠긴_기기에서는_바꿀_수_없다() {
        Cookie mom = createFamily("mom_new");
        Cookie child = session(join(invite(mom, registerChild(mom))));
        assertThat(changePassword(child, "null", "brand-new1")).hasStatus(403);
        assertThat(count("account")).isEqualTo(1);

        leaveFor(mom, 6);
        assertThat(changePassword(mom, "\"" + PASSWORD + "\"", "brand-new1")).hasStatus(423);
    }

    private MvcTestResult password(Cookie phone) {
        return mvc.get().uri("/api/password").cookie(phone).exchange();
    }

    private MvcTestResult changePassword(Cookie phone, String current, String password) {
        return mvc.put().uri("/api/password").cookie(phone).contentType(MediaType.APPLICATION_JSON)
                .content("{\"current\":%s,\"password\":\"%s\"}".formatted(current, password)).exchange();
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
    void 구성원은_가족을_등록할_수_없고_구성원_등록에는_생년월일이_필요하다() {
        assertThat(post(MINJUN, "/api/members", "{\"name\":\"동생\",\"role\":\"MEMBER\",\"birthDate\":\"2020-01-01\"}")).hasStatus(403);
        assertThat(post(MOM, "/api/members", "{\"name\":\"동생\",\"role\":\"MEMBER\"}")).hasStatus(400);
        assertThat(post(MOM, "/api/members", "{\"name\":\"동생\",\"role\":\"MEMBER\",\"birthDate\":\"2999-01-01\"}")).hasStatus(400);
        assertThat(post(MOM, "/api/members", "{\"name\":\" 민준 \",\"role\":\"MEMBER\",\"birthDate\":\"2020-01-01\"}")).hasStatus(409);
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

    private long registerChild(Cookie keeper) {
        MvcTestResult result = mvc.post().uri("/api/members").cookie(keeper).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"새 아이\",\"role\":\"MEMBER\",\"birthDate\":\"2016-03-01\"}").exchange();
        assertThat(result).hasStatusOk();
        List<Integer> ids = JsonPath.read(body(result), "$[?(@.role == 'MEMBER')].id");
        return ids.getFirst();
    }

    private String invite(Cookie keeper, long memberId) {
        MvcTestResult result = mvc.post().uri("/api/members/" + memberId + "/invitation?replace=true").cookie(keeper).exchange();
        assertThat(result).hasStatusOk();
        return JsonPath.read(body(result), "$.token");
    }

    private MvcTestResult requestInvitation(Cookie keeper, long memberId) {
        return mvc.post().uri("/api/members/" + memberId + "/invitation").cookie(keeper).exchange();
    }

    private long registerDad(Cookie keeper) {
        assertThat(mvc.post().uri("/api/members").cookie(keeper).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"새 아빠\",\"role\":\"KEEPER\"}")).hasStatusOk();
        return jdbc.queryForObject("SELECT max(id) FROM member", Long.class);
    }

    private long idOf(Cookie session) {
        return ((Number) JsonPath.read(body(me(session)), "$.id")).longValue();
    }

    private static int status(MvcTestResult result) {
        return result.getResponse().getStatus();
    }

    /** 같은 요청을 한꺼번에 보내고 답한 상태 코드를 모은다. */
    private static List<Integer> statuses(int count, IntFunction<MvcTestResult> send) throws Exception {
        List<Integer> answers = new ArrayList<>();
        for (var result : together(IntStream.range(0, count).<Callable<MvcTestResult>>mapToObj(i -> () -> send.apply(i)).toList())) {
            answers.add(status(result.get()));
        }
        return answers;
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
        set(cookie, PinLock.LAST_SEEN, minutes);
    }

    /** 세션에 적힌 때를 몇 분 전으로 돌린다. */
    private void set(Cookie cookie, String name, int minutesAgo) {
        String id = new String(Base64.getDecoder().decode(cookie.getValue()));
        save(sessions, id, name, System.currentTimeMillis() - Duration.ofMinutes(minutesAgo).toMillis());
    }

    private static <S extends Session> void save(SessionRepository<S> sessions, String id, String name, long value) {
        S session = sessions.findById(id);
        session.setAttribute(name, value);
        sessions.save(session);
    }

    private Object joinedAt(Cookie keeper, long memberId) {
        List<Object> found = JsonPath.read(body(mvc.get().uri("/api/members").cookie(keeper).exchange()),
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
