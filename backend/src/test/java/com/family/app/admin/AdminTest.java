package com.family.app.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import com.family.app.IntegrationTest;
import com.family.app.member.LoginMember;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import jakarta.servlet.http.Cookie;

/** 관리자는 실제로 로그인한 세션 쿠키로 확인한다. */
class AdminTest extends IntegrationTest {

    private static final String LOGIN_ID = "operator", PASSWORD = UUID.randomUUID().toString();
    private static final String MONTH = "2026-12";

    record Endpoint(HttpMethod method, String uri) {
    }

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @DynamicPropertySource
    static void credential(DynamicPropertyRegistry registry) {
        String hash = new BCryptPasswordEncoder(4).encode(PASSWORD);
        registry.add("APP_ADMIN_LOGIN_ID", () -> LOGIN_ID);
        registry.add("APP_ADMIN_PASSWORD_HASH", () -> hash);
    }

    @BeforeEach
    void cleanAdmin() {
        jdbc.update("DELETE FROM admin_audit");
        jdbc.update("UPDATE admin_lock SET failed_count = 0, locked_until = NULL");
    }

    @Test
    void 가족은_관리자_API를_하나도_부를_수_없다() {
        List<Endpoint> all = endpoints(uri -> uri.startsWith("/api/admin/") && !uri.equals("/api/admin/login"));
        assertThat(all).hasSizeGreaterThanOrEqualTo(8);
        for (Endpoint e : all) {
            assertThat(mvc.method(e.method()).uri(e.uri())).as("로그인 안 함 %s", e).hasStatus(401);
            for (long id : List.of(MOM, MINJUN)) {
                assertThat(mvc.method(e.method()).uri(e.uri()).with(authentication(UsernamePasswordAuthenticationToken
                        .authenticated(new LoginMember(id, 0, false), null, List.of())))).as("%d %s", id, e).hasStatus(403);
            }
        }
        assertThat(count("admin_audit")).isZero();
    }

    /** 앞으로 더해지는 가족용 API(승인, 요청 올리기, 편지)도 저절로 확인된다. */
    @Test
    void 관리자는_가족용_API를_하나도_부를_수_없다() {
        Cookie admin = admin();
        List<Endpoint> all = endpoints(uri -> !uri.startsWith("/api/admin/") && !uri.startsWith("/api/auth/")
                && !uri.startsWith("/api/local/") && uri.startsWith("/api/"));
        assertThat(all).contains(new Endpoint(HttpMethod.POST, "/api/requests/1/decision"), new Endpoint(HttpMethod.POST, "/api/requests/agenda"));
        for (Endpoint e : all) {
            // 가족 화면이 보내는 표시를 흉내 내도 마찬가지다
            assertThat(mvc.method(e.method()).uri(e.uri()).cookie(admin).header("X-Acting-As", MOM)
                    .contentType(MediaType.APPLICATION_JSON).content("{}")).as("%s", e).hasStatus(401);
        }
        assertThat(mvc.post().uri("/api/auth/unlock").cookie(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"pin\":\"2580\"}")).hasStatus(401);
    }

    @Test
    void 관리자는_대기인_요청을_결정하지_못한다() {
        long request = submitAllowance();

        assertThat(mvc.post().uri("/api/requests/" + request + "/decision").cookie(admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVED\"}")).hasStatus(401);

        assertThat(jdbc.queryForObject("SELECT status FROM family_request", String.class)).isEqualTo("PENDING");
        assertThat(count("allowance_entry")).isZero();
    }

    @Test
    void 틀린_비밀번호를_동시에_많이_보내도_다섯_번까지만_비교한다() throws Exception {
        List<Integer> answers = new ArrayList<>();
        for (var result : together(IntStream.range(0, 30)
                .<Callable<MvcTestResult>>mapToObj(i -> () -> login(LOGIN_ID, "wrong-password-" + i)).toList())) {
            answers.add(status(result.get()));
        }

        assertThat(answers).containsOnly(401, 429);
        assertThat(answers.stream().filter(s -> s == 401).count()).isEqualTo(5);
        assertThat(login(LOGIN_ID, PASSWORD)).hasStatus(429);

        jdbc.update("UPDATE admin_lock SET locked_until = now() - interval '1 second'");
        assertThat(login(LOGIN_ID, PASSWORD)).hasStatus(204);
        assertThat(jdbc.queryForObject("SELECT failed_count FROM admin_lock", Integer.class)).isZero();
    }

    @Test
    void 아이디가_틀려도_비밀번호가_틀린_것과_같은_답을_준다() {
        MvcTestResult wrongId = login("someone", PASSWORD);
        assertThat(wrongId).hasStatus(401);
        assertThat(body(wrongId)).isEqualTo(body(login(LOGIN_ID, "wrong-password")));
    }

    @Test
    void 로그인하면_세션을_새로_만들고_삼십_분_동안_안_쓰면_끊긴다() {
        Cookie family = session(mvc.post().uri("/api/local/login/" + MOM).exchange());
        assertThat(jdbc.queryForObject("SELECT max_inactive_interval FROM spring_session", Long.class))
                .isEqualTo(Duration.ofDays(180).toSeconds());

        MvcTestResult loggedIn = mvc.post().uri("/api/admin/login").cookie(family).contentType(MediaType.APPLICATION_JSON)
                .content(credentials(LOGIN_ID, PASSWORD)).exchange();
        Cookie admin = session(loggedIn);
        assertThat(admin.getValue()).isNotEqualTo(family.getValue());
        assertThat(mvc.get().uri("/api/me").cookie(family)).hasStatus(401);

        idleFor(29);
        assertThat(as(admin, HttpMethod.GET, "/api/admin/audit")).hasStatusOk();
        idleFor(31);
        assertThat(as(admin, HttpMethod.GET, "/api/admin/audit")).hasStatus(401);

        // 같은 브라우저에서 다시 가족으로 들어가면 가족의 기간으로 돌아간다
        Cookie again = session(mvc.post().uri("/api/local/login/" + MOM).cookie(admin()).exchange());
        assertThat(mvc.get().uri("/api/me").cookie(again)).hasStatusOk();
        assertThat(jdbc.queryForObject("SELECT min(max_inactive_interval) FROM spring_session WHERE max_inactive_interval > 1800", Long.class))
                .isEqualTo(Duration.ofDays(180).toSeconds());
        assertThat(as(again, HttpMethod.GET, "/api/admin/audit")).hasStatus(403);
    }

    @Test
    void 로그아웃하면_끊긴다() {
        Cookie admin = admin();
        assertThat(as(admin, HttpMethod.POST, "/api/admin/logout")).hasStatus(204);
        assertThat(as(admin, HttpMethod.GET, "/api/admin/families")).hasStatus(401);
    }

    @Test
    void 환경_변수의_비밀번호를_바꾸거나_비우면_옛_로그인은_통하지_않는다() {
        var encoder = new BCryptPasswordEncoder(4);
        LoginAdmin old = new AdminCredential(LOGIN_ID, "old-hash", encoder).login();
        assertThat(new AdminCredential(LOGIN_ID, "old-hash", encoder).accepts(old)).isTrue();
        assertThat(new AdminCredential(LOGIN_ID, "new-hash", encoder).accepts(old)).isFalse();
        LoginAdmin blank = new AdminCredential("", "", encoder).login();
        assertThat(new AdminCredential("", "", encoder).accepts(blank)).isFalse();
    }

    /** 이름과 구성원이 같은 집이 많아서, 이름만 보면 엉뚱한 집의 링크를 건넬 수 있다. */
    @Test
    void 로그인_아이디나_가족_번호로도_찾고_어느_집인지_아이디로_구분한다() {
        Cookie admin = admin();
        jdbc.update("INSERT INTO account (member_id, login_id, password_hash) VALUES (?, 'mom_one', 'x')", MOM);

        for (String word : List.of("mom_one", " MOM_ONE ", "1")) {
            assertThat(mvc.get().uri("/api/admin/families?q={q}", word).cookie(admin)).as(word).bodyJson()
                    .extractingPath("$[*].loginIds[*]").asArray().containsExactly("mom_one");
        }
        assertThat(mvc.get().uri("/api/admin/families?q=mom_").cookie(admin)).bodyJson().extractingPath("$").asArray().isEmpty();
        assertThat(as(admin, HttpMethod.GET, "/api/admin/families/1?month=" + MONTH)).bodyJson()
                .extractingPath("$.loginIds['" + MOM + "']").isEqualTo("mom_one");
        // PostgreSQL이 받지 못하는 글자로 찾아도 500이 아니다
        assertThat(mvc.get().uri("/api/admin/families?q=%00").cookie(admin)).hasStatusOk();
    }

    @Test
    void 가족이나_구성원의_이름으로_가족을_찾는다() {
        Cookie admin = admin();
        MvcTestResult byMember = mvc.get().uri("/api/admin/families?q={q}", "옆집 엄").cookie(admin).exchange();
        assertThat(byMember).bodyJson().extractingPath("$[*].name").asArray().containsExactly("옆집");
        assertThat(byMember).bodyJson().extractingPath("$[0].memberNames").asArray().containsExactly("옆집 엄마");
        assertThat(mvc.get().uri("/api/admin/families?q={q}", "우리").cookie(admin)).bodyJson()
                .extractingPath("$[*].name").asArray().containsExactly("우리 집");
        assertThat(mvc.get().uri("/api/admin/families").cookie(admin)).bodyJson().extractingPath("$").asArray().hasSize(2);
        assertThat(mvc.get().uri("/api/admin/families?q=%25").cookie(admin)).bodyJson().extractingPath("$").asArray().isEmpty();
    }

    @Test
    void 가족을_열면_살림지기가_보는_것이_모두_보이고_기록이_남는다() {
        long request = submitAllowance();
        assertThat(post(MOM, "/api/requests/" + request + "/decision", "{\"decision\":\"APPROVED\",\"comment\":\"그래\"}")).hasStatusOk();
        String month = java.time.YearMonth.now(java.time.ZoneId.of("Asia/Seoul")).toString();
        assertThat(put(DAD, "/api/spending/" + month,
                "{\"expenses\":{\"LIVING\":{\"amount\":1000}},\"regularAllowances\":{\"4\":{\"amount\":500}}}")).hasStatusOk();

        MvcTestResult opened = as(admin(), HttpMethod.GET, "/api/admin/families/1?month=" + month);

        assertThat(opened).hasStatusOk();
        assertThat(opened).bodyJson().extractingPath("$.members[*].name").asArray().containsExactly("엄마", "아빠", "민준", "서연");
        assertThat(opened).bodyJson().extractingPath("$.requests[0].approvers[0].comment").isEqualTo("그래");
        // 결과를 올린 사람이 봤는지는 관리자에게도 새 결과로 보이지 않고, 열어봐도 바뀌지 않는다
        assertThat(opened).bodyJson().extractingPath("$.requests[0].newResult").isEqualTo(false);
        assertThat(jdbc.queryForObject("SELECT result_seen_at IS NULL FROM family_request", Boolean.class)).isTrue();
        // 용돈 3000 + 정기 500 + 생활비 1000
        assertThat(opened).bodyJson().extractingPath("$.spending.total").asNumber().isEqualTo(4500);
        assertThat(opened).bodyJson().extractingPath("$.spending.lastChanges").asArray().hasSize(2);
        assertThat(audits()).containsExactly("VIEW_FAMILY 1 null");
        assertThat(as(admin(), HttpMethod.GET, "/api/admin/families/999?month=" + month)).hasStatus(404);
    }

    @Test
    void 편지는_내용을_열_때마다_기록이_남고_읽은_시각은_그대로다() {
        Cookie admin = admin();
        assertThat(post(MOM, "/api/letters", "{\"idempotencyKey\":\"%s\",\"body\":\"둘만의 이야기\",\"recipientIds\":[%d]}"
                .formatted(UUID.randomUUID(), MINJUN))).hasStatusOk();
        long letter = jdbc.queryForObject("SELECT max(id) FROM letter", Long.class);

        MvcTestResult family = as(admin, HttpMethod.GET, "/api/admin/families/1?month=" + MONTH);
        assertThat(family).bodyJson().extractingPath("$.letters[0].senderName").isEqualTo("엄마");
        assertThat(family).bodyJson().extractingPath("$.letters[0].recipients[*].name").asArray().containsExactly("민준");
        assertThat(body(family)).doesNotContain("둘만의 이야기");
        assertThat(as(admin, HttpMethod.GET, "/api/admin/families/2?month=" + MONTH)).bodyJson().extractingPath("$.letters").asArray().isEmpty();

        assertThat(as(admin, HttpMethod.GET, "/api/admin/letters/" + letter)).bodyJson().extractingPath("$.body").isEqualTo("둘만의 이야기");
        assertThat(as(admin, HttpMethod.GET, "/api/admin/letters/999999")).hasStatus(404);

        assertThat(jdbc.queryForObject("SELECT read_at IS NULL FROM letter_recipient", Boolean.class)).isTrue();
        assertThat(audits()).containsExactly("VIEW_FAMILY 1 null", "VIEW_FAMILY 2 null", "OPEN_LETTER 1 " + letter);
    }

    @Test
    void 사진은_열_때마다_기록이_남고_지울_수는_없다() throws Exception {
        Cookie admin = admin();
        long photo = photo();

        assertThat(as(admin, HttpMethod.GET, "/api/admin/families/1?month=" + MONTH)).bodyJson()
                .extractingPath("$.photos[0].caption").isEqualTo("바다에서");
        assertThat(as(admin, HttpMethod.GET, "/api/admin/families/2?month=" + MONTH)).bodyJson().extractingPath("$.photos").asArray().isEmpty();
        assertThat(as(admin, HttpMethod.GET, "/api/admin/photos/" + photo + "/image")).hasStatusOk()
                .hasHeader("Content-Type", "image/jpeg").hasHeader("Cache-Control", "no-store");
        assertThat(as(admin, HttpMethod.GET, "/api/admin/photos/999999/image")).hasStatus(404);
        assertThat(audits()).containsExactly("VIEW_FAMILY 1 null", "VIEW_FAMILY 2 null", "OPEN_PHOTO 1 " + photo);

        // 가족용 주소로는 관리자도 못 연다
        assertThat(as(admin, HttpMethod.DELETE, "/api/photos/" + photo)).hasFailed();
        assertThat(count("photo")).isEqualTo(1);
    }

    @Test
    void 공지는_가족을_열면_보이고_올리거나_내릴_수는_없다() throws Exception {
        Cookie admin = admin();
        String body = "{\"idempotencyKey\":\"%s\",\"body\":\"토요일 6시 출발\",\"showUntil\":\"%s\"}"
                .formatted(UUID.randomUUID(), java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul")));
        assertThat(post(MOM, "/api/bulletins", body)).hasStatusOk();
        long id = jdbc.queryForObject("SELECT id FROM bulletin", Long.class);

        assertThat(as(admin, HttpMethod.GET, "/api/admin/families/1?month=" + MONTH)).bodyJson()
                .extractingPath("$.bulletins[0].body").isEqualTo("토요일 6시 출발");
        assertThat(as(admin, HttpMethod.GET, "/api/admin/families/2?month=" + MONTH)).bodyJson().extractingPath("$.bulletins").asArray().isEmpty();
        assertThat(as(admin, HttpMethod.DELETE, "/api/bulletins/" + id)).hasFailed();
        assertThat(count("bulletin")).isEqualTo(1);
    }

    private long photo() throws Exception {
        var file = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(40, 30, java.awt.image.BufferedImage.TYPE_INT_RGB), "jpeg", file);
        assertThat(post(MOM, "/api/photos", "{\"idempotencyKey\":\"%s\",\"caption\":\"바다에서\",\"jpeg\":\"%s\"}"
                .formatted(UUID.randomUUID(), java.util.Base64.getEncoder().encodeToString(file.toByteArray())))).hasStatusOk();
        return jdbc.queryForObject("SELECT max(id) FROM photo", Long.class);
    }

    @Test
    void 예약한_편지는_도착할_때를_함께_보여준다() {
        Cookie admin = admin();
        java.time.LocalDate tomorrow = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul")).plusDays(1);
        assertThat(post(MOM, "/api/letters", "{\"idempotencyKey\":\"%s\",\"body\":\"생일 축하해\",\"recipientIds\":[%d],\"arriveOn\":\"%s\"}"
                .formatted(UUID.randomUUID(), MINJUN, tomorrow))).hasStatusOk();

        assertThat(as(admin, HttpMethod.GET, "/api/admin/families/1?month=" + MONTH)).bodyJson().extractingPath("$.letters[0].arrivesAt")
                .isEqualTo(tomorrow.atTime(8, 0).atZone(java.time.ZoneId.of("Asia/Seoul")).toInstant().toString());
    }

    /** 편지 번호와 구성원 번호는 겹칠 수 있다. */
    @Test
    void 편지를_연_기록에_번호가_같은_사람의_이름이_붙지_않는다() {
        jdbc.update("INSERT INTO admin_audit (action, family_id, target_id, at) VALUES ('OPEN_LETTER', 1, ?, now())", MINJUN);
        jdbc.update("INSERT INTO admin_audit (action, family_id, target_id, at) VALUES ('OPEN_PHOTO', 1, ?, now())", MINJUN);
        assertThat(as(admin(), HttpMethod.GET, "/api/admin/audit")).bodyJson().extractingPath("$[0].targetName").isNull();
    }

    @Test
    void 이름을_고치되_같은_집에_같은_이름은_둘_수_없다() {
        Cookie admin = admin();
        long child = registerChild("동셍");

        assertThat(rename(admin, child, " 동생 ")).hasStatusOk().bodyJson().extractingPath("$[4].name").isEqualTo("동생");
        assertThat(rename(admin, child, "동생")).hasStatusOk();
        assertThat(rename(admin, child, "민준")).hasStatus(409);
        assertThat(rename(admin, child, " ")).hasStatus(400);
        assertThat(rename(admin, child, "옆집 엄마")).hasStatusOk();
        assertThat(rename(admin, 999, "동생")).hasStatus(404);

        // 거절된 것은 기록에도 남지 않는다
        assertThat(audits()).hasSize(3).containsOnly("RENAME_MEMBER 1 " + child);
    }

    @Test
    void 들어온_적_없는_사람만_지울_수_있고_기록은_남는다() {
        Cookie admin = admin();
        long child = registerChild("동생");

        assertThat(as(admin, HttpMethod.DELETE, "/api/admin/members/" + child)).hasStatusOk();
        assertThat(as(admin, HttpMethod.DELETE, "/api/admin/members/" + MINJUN)).hasStatus(409);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM member WHERE id = ?", Integer.class, child)).isZero();
        assertThat(audits()).containsExactly("REMOVE_MEMBER 1 " + child);
        assertThat(as(admin, HttpMethod.GET, "/api/admin/audit")).bodyJson().extractingPath("$[0].targetName").isNull();
    }

    @Test
    void 새_링크를_만들면_그_사람의_기기와_그가_만든_링크가_끊기고_링크_값은_기록하지_않는다() {
        Cookie admin = admin();
        Cookie mom = createFamily();
        long momId = idOf(mom);
        assertThat(mvc.post().uri("/api/members").cookie(mom).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"새 아빠\",\"role\":\"KEEPER\"}")).hasStatusOk();
        long dad = momId + 1;
        String linkForDad = token(as(mom, HttpMethod.POST, "/api/members/" + dad + "/invitation"));

        MvcTestResult issued = as(admin, HttpMethod.POST, "/api/admin/members/" + momId + "/invitation");

        assertThat(issued).hasStatusOk();
        assertThat(jdbc.queryForObject("SELECT issued_by FROM invitation WHERE member_id = ?", Long.class, momId)).isNull();
        assertThat(mvc.get().uri("/api/me").cookie(mom)).hasStatus(401);
        assertThat(join(linkForDad)).hasStatus(400);
        Cookie momAgain = session(join(token(issued)));
        assertThat(mvc.get().uri("/api/me").cookie(momAgain)).bodyJson().extractingPath("$.name").isEqualTo("새 엄마");
        assertThat(audits()).containsExactly("ISSUE_LINK " + familyOf(momId) + " " + momId);
        assertThat(jdbc.queryForList("SELECT * FROM admin_audit").toString()).doesNotContain(token(issued));
    }

    @Test
    void 관리자가_만든_링크가_있으면_살림지기에게_만든_사람_없이_알려준다() {
        Cookie admin = admin();
        assertThat(as(admin, HttpMethod.POST, "/api/admin/members/" + MINJUN + "/invitation")).hasStatusOk();

        MvcTestResult refused = post(MOM, "/api/members/" + MINJUN + "/invitation", "");
        assertThat(refused).hasStatus(409);
        assertThat(body(refused)).contains("링크가 있어요. (").contains("에 만듦)").doesNotContain("null").doesNotContain("관리자");
        // 관리자에게도 살아 있는 링크를 먼저 알려준다
        assertThat(as(admin, HttpMethod.POST, "/api/admin/members/" + MINJUN + "/invitation")).hasStatus(409);
        assertThat(as(admin, HttpMethod.POST, "/api/admin/members/" + MINJUN + "/invitation?replace=true")).hasStatusOk();
        assertThat(audits()).hasSize(2);
    }

    @Test
    void 모든_기기에서_로그아웃시키면_그가_만든_링크도_못_쓰게_된다() {
        Cookie admin = admin();
        Cookie mom = createFamily();
        long momId = idOf(mom);
        assertThat(mvc.post().uri("/api/members").cookie(mom).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"새 아빠\",\"role\":\"KEEPER\"}")).hasStatusOk();
        String linkForDad = token(as(mom, HttpMethod.POST, "/api/members/" + (momId + 1) + "/invitation"));

        assertThat(as(admin, HttpMethod.POST, "/api/admin/members/" + momId + "/logout")).hasStatus(204);

        assertThat(mvc.get().uri("/api/me").cookie(mom)).hasStatus(401);
        assertThat(join(linkForDad)).hasStatus(400);
        assertThat(audits()).containsExactly("END_LOGINS " + familyOf(momId) + " " + momId);
    }

    @Test
    void 기록을_남기지_못하면_열어볼_수도_바꿀_수도_없다() throws Exception {
        Cookie admin = admin();
        long photo = photo();
        long child = registerChild("동생");
        assertThat(post(MOM, "/api/letters", "{\"idempotencyKey\":\"%s\",\"body\":\"둘만의 이야기\",\"recipientIds\":[%d]}"
                .formatted(UUID.randomUUID(), MINJUN))).hasStatusOk();
        long letter = jdbc.queryForObject("SELECT max(id) FROM letter", Long.class);
        jdbc.execute("ALTER TABLE admin_audit ADD CONSTRAINT broken CHECK (false)");
        try {
            for (Endpoint e : List.of(new Endpoint(HttpMethod.GET, "/api/admin/families/1?month=" + MONTH),
                    new Endpoint(HttpMethod.GET, "/api/admin/letters/" + letter),
                    new Endpoint(HttpMethod.GET, "/api/admin/photos/" + photo + "/image"),
                    new Endpoint(HttpMethod.DELETE, "/api/admin/members/" + child),
                    new Endpoint(HttpMethod.POST, "/api/admin/members/" + child + "/invitation"),
                    new Endpoint(HttpMethod.POST, "/api/admin/members/" + child + "/logout"))) {
                assertThat(as(admin, e.method(), e.uri())).as("%s", e).hasFailed();
            }
            assertThat(rename(admin, child, "바뀐 이름")).hasFailed();
        } finally {
            jdbc.execute("ALTER TABLE admin_audit DROP CONSTRAINT broken");
        }
        assertThat(jdbc.queryForMap("SELECT name, login_version FROM member WHERE id = ?", child))
                .containsEntry("name", "동생").containsEntry("login_version", 0);
        assertThat(count("invitation")).isZero();
    }

    @RepeatedTest(5)
    void 관리자와_살림지기가_동시에_링크를_만들면_먼저_만든_링크가_살아남는다() throws Exception {
        Cookie admin = admin();
        var results = together(() -> as(admin, HttpMethod.POST, "/api/admin/members/" + MINJUN + "/invitation"),
                () -> post(MOM, "/api/members/" + MINJUN + "/invitation", ""));

        assertThat(List.of(status(results.get(0).get()), status(results.get(1).get()))).containsExactlyInAnyOrder(200, 409);
        MvcTestResult made = status(results.get(0).get()) == 200 ? results.get(0).get() : results.get(1).get();
        assertThat(join(token(made))).hasStatus(204);
    }

    @RepeatedTest(5)
    void 관리자가_지우는_것과_링크로_들어오는_것이_겹쳐도_하나만_된다() throws Exception {
        Cookie admin = admin();
        long child = registerChild("동생");
        String link = token(post(MOM, "/api/members/" + child + "/invitation", ""));

        var results = together(() -> join(link), () -> as(admin, HttpMethod.DELETE, "/api/admin/members/" + child));

        assertThat(List.of(status(results.get(0).get()), status(results.get(1).get()))).isIn(List.of(204, 409), List.of(400, 200));
    }

    /** 실제로 등록된 주소를 모두 모은다. 주소를 하나씩 적으면 새로 더한 것을 빠뜨린다. */
    private List<Endpoint> endpoints(Predicate<String> filter) {
        return mappings.getHandlerMethods().keySet().stream()
                .flatMap(info -> info.getPatternValues().stream().filter(filter)
                        .flatMap(uri -> info.getMethodsCondition().getMethods().stream()
                                .map(m -> new Endpoint(m.asHttpMethod(), uri.replace("{month}", MONTH).replaceAll("\\{\\w+}", "1")))))
                .toList();
    }

    private Cookie admin() {
        MvcTestResult result = login(LOGIN_ID, PASSWORD);
        assertThat(result).hasStatus(204);
        return session(result);
    }

    private MvcTestResult login(String loginId, String password) {
        return mvc.post().uri("/api/admin/login").contentType(MediaType.APPLICATION_JSON)
                .content(credentials(loginId, password)).exchange();
    }

    private static String credentials(String loginId, String password) {
        return "{\"loginId\":\"%s\",\"password\":\"%s\"}".formatted(loginId, password);
    }

    private MvcTestResult as(Cookie session, HttpMethod method, String uri) {
        return mvc.method(method).uri(uri).cookie(session).exchange();
    }

    private MvcTestResult rename(Cookie admin, long id, String name) {
        return mvc.put().uri("/api/admin/members/" + id + "/name").cookie(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"%s\"}".formatted(name)).exchange();
    }

    private MvcTestResult join(String token) {
        return mvc.post().uri("/api/auth/join").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"%s\",\"pin\":\"2580\"}".formatted(token)).exchange();
    }

    /** 살림지기 한 명뿐인 새 가족을 만들고 그 살림지기로 로그인한다. */
    private Cookie createFamily() {
        MvcTestResult created = mvc.post().uri("/api/auth/families").contentType(MediaType.APPLICATION_JSON)
                .content("{\"familyName\":\"새 가족\",\"name\":\"새 엄마\",\"loginId\":\"mom_new\",\"password\":\"right-pass1\",\"pin\":\"2580\"}").exchange();
        assertThat(created).hasStatus(204);
        return session(created);
    }

    private long registerChild(String name) {
        assertThat(post(MOM, "/api/members", "{\"name\":\"%s\",\"role\":\"MEMBER\",\"birthDate\":\"2018-03-01\"}".formatted(name))).hasStatusOk();
        return jdbc.queryForObject("SELECT max(id) FROM member", Long.class);
    }

    private long submitAllowance() {
        assertThat(post(MINJUN, "/api/requests/allowance", "{\"idempotencyKey\":\"%s\",\"amount\":3000,\"reason\":\"미술 준비물\"}"
                .formatted(UUID.randomUUID()))).hasStatusOk();
        return jdbc.queryForObject("SELECT max(id) FROM family_request", Long.class);
    }

    private void idleFor(int minutes) {
        jdbc.update("UPDATE spring_session SET last_access_time = ?", System.currentTimeMillis() - Duration.ofMinutes(minutes).toMillis());
    }

    private long idOf(Cookie session) {
        return ((Number) JsonPath.read(body(mvc.get().uri("/api/me").cookie(session).exchange()), "$.id")).longValue();
    }

    private long familyOf(long memberId) {
        return jdbc.queryForObject("SELECT family_id FROM member WHERE id = ?", Long.class, memberId);
    }

    private List<String> audits() {
        return jdbc.query("SELECT action, family_id, target_id FROM admin_audit ORDER BY id",
                (rs, i) -> rs.getString(1) + " " + rs.getLong(2) + " " + rs.getObject(3));
    }

    private static String token(MvcTestResult issued) {
        return JsonPath.read(body(issued), "$.token");
    }

    private static Cookie session(MvcTestResult result) {
        return result.getResponse().getCookie("SESSION");
    }

    private static int status(MvcTestResult result) {
        return result.getResponse().getStatus();
    }

    private static String body(MvcTestResult result) {
        return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }
}
