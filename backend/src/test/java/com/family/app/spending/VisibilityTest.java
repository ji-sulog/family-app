package com.family.app.spending;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.family.app.IntegrationTest;
import com.family.app.member.Visibility;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

class VisibilityTest extends IntegrationTest {

    static final String URI = SpendingTest.URI;

    @Autowired
    SpendingService spending;

    @BeforeEach
    void expenses() {
        SpendingTest.update(spending,
                Map.of(ExpenseCategory.LIVING, 1_234_567L, ExpenseCategory.TRAVEL, 320_000L),
                Map.of(MINJUN, 70_001L, SEOYEON, 10_000L));
    }

    String json(long memberId) throws Exception {
        MvcTestResult result = get(memberId, URI);
        assertThat(result).hasStatusOk();
        return result.getResponse().getContentAsString();
    }

    MvcTestResult askToWiden(long memberId) {
        return askToWiden(memberId, UUID.randomUUID());
    }

    MvcTestResult askToWiden(long memberId, UUID key) {
        return post(memberId, "/api/requests/visibility",
                "{\"idempotencyKey\": \"%s\", \"reason\": \"생활비도 보고 싶어요\"}".formatted(key));
    }

    @Test
    void 공동_지출만_보는_구성원의_응답에는_나머지_카테고리와_합계와_형제_용돈이_없다() throws Exception {
        String body = json(SEOYEON);

        assertThat(JsonPath.<java.util.List<String>>read(body, "$.expenses[*].category"))
                .containsExactly("DINING", "TRAVEL", "OCCASION");
        assertThat(JsonPath.<Object>read(body, "$.total")).isNull();
        assertThat(JsonPath.<String>read(body, "$.visibility")).isEqualTo("SHARED_ONLY");
        assertThat(body).doesNotContain("1234567", "LIVING", "생활비", "민준", "70001");
    }

    @Test
    void 전체_공개인_구성원은_모든_카테고리를_보지만_합계에_형제_용돈은_섞이지_않는다() throws Exception {
        String body = json(MINJUN);

        assertThat(JsonPath.<java.util.List<?>>read(body, "$.expenses")).hasSize(ExpenseCategory.values().length);
        assertThat(JsonPath.<Integer>read(body, "$.total")).isEqualTo(1_234_567 + 320_000 + 70_001);
        assertThat(body).doesNotContain("서연");
    }

    @Test
    void 확장_요청이_승인되면_전체_공개로_바뀐다() throws Exception {
        MvcTestResult submitted = askToWiden(SEOYEON);
        assertThat(submitted).hasStatusOk();
        int id = JsonPath.read(submitted.getResponse().getContentAsString(), "$.id");
        assertThat(json(SEOYEON)).doesNotContain("LIVING");

        assertThat(post(DAD, "/api/requests/" + id + "/decision", "{\"decision\": \"APPROVED\"}")).hasStatusOk();

        assertThat(json(SEOYEON)).contains("LIVING");
        assertThat(count("allowance_entry")).as("정기 용돈 두 줄 그대로").isEqualTo(2);
        assertThat(askToWiden(SEOYEON)).hasStatus(400);
    }

    @Test
    void 답을_못_받고_다시_보낸_확장_요청은_그_사이_승인됐어도_처음_요청을_돌려준다() throws Exception {
        UUID key = UUID.randomUUID();
        int id = JsonPath.read(askToWiden(SEOYEON, key).getResponse().getContentAsString(), "$.id");
        post(DAD, "/api/requests/" + id + "/decision", "{\"decision\": \"APPROVED\"}");

        assertThat(askToWiden(SEOYEON, key)).hasStatusOk().bodyJson().extractingPath("$.id").isEqualTo(id);
    }

    @RepeatedTest(5)
    void 확장_요청은_답을_받기_전에_또_올릴_수_없다() throws Exception {
        var results = together(() -> askToWiden(SEOYEON), () -> askToWiden(SEOYEON));

        assertThat(List.of(results.get(0).get().getResponse().getStatus(), results.get(1).get().getResponse().getStatus()))
                .containsExactlyInAnyOrder(200, 409);
        assertThat(count("family_request")).isEqualTo(1);
    }

    @Test
    void 확장_요청이_반려되면_그대로다() throws Exception {
        int id = JsonPath.read(askToWiden(SEOYEON).getResponse().getContentAsString(), "$.id");

        assertThat(post(MOM, "/api/requests/" + id + "/decision",
                "{\"decision\": \"REJECTED\", \"comment\": \"내년에 다시 얘기하자\"}")).hasStatusOk();

        assertThat(json(SEOYEON)).doesNotContain("LIVING");
        assertThat(askToWiden(MOM)).hasStatus(403);
    }

    @Test
    void 공개_범위는_같은_가족의_살림지기만_바꾼다() throws Exception {
        String full = "{\"visibility\": \"FULL\"}";
        assertThat(put(SEOYEON, "/api/members/4/visibility", full)).hasStatus(403);
        assertThat(put(NEIGHBOR, "/api/members/4/visibility", full)).hasStatus(404);
        assertThat(put(MOM, "/api/members/2/visibility", full)).hasStatus(404);
        assertThat(put(MOM, "/api/members/4/visibility", "{}")).hasStatus(400);
        assertThat(json(SEOYEON)).doesNotContain("LIVING");

        assertThat(put(MOM, "/api/members/4/visibility", full)).hasStatusOk();
        assertThat(json(SEOYEON)).contains("LIVING");
        assertThat(put(MOM, "/api/members/3/visibility", "{\"visibility\": \"SHARED_ONLY\"}")).hasStatusOk();
        assertThat(json(MINJUN)).doesNotContain("LIVING");
    }

    @Test
    void 형제의_공개_범위는_구성원에게_알려주지_않는다() {
        assertThat(get(MOM, "/api/members")).bodyJson().extractingPath("$[2].visibility").isEqualTo("FULL");
        assertThat(get(SEOYEON, "/api/members")).bodyJson().extractingPath("$[2].visibility").isNull();
    }

    @Test
    void 만_14세가_되는_해부터_전체_공개를_권한다() {
        assertThat(Visibility.recommendedFor(LocalDate.of(2012, 12, 31), 2026)).isEqualTo(Visibility.FULL);
        assertThat(Visibility.recommendedFor(LocalDate.of(2013, 1, 1), 2026)).isEqualTo(Visibility.SHARED_ONLY);
    }
}
