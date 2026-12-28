package com.family.app.memo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import com.family.app.IntegrationTest;
import com.family.app.common.DomainException;
import com.family.app.memo.MemoService.MemoView;
import com.family.app.member.Member;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class MemoTest extends IntegrationTest {

    static final String BODY = "오늘은 조금 속상했다";

    @Autowired
    MemoService service;

    long write(long who) {
        return service.submit(member(who), new MemoWrite(UUID.randomUUID(), BODY)).id();
    }

    @Test
    void 쓴_사람만_읽고_고치고_지운다() {
        long id = write(MINJUN);
        String uri = "/api/memo/" + id;
        String edit = "{\"version\": 0, \"body\": \"남이 고친 글\"}";

        for (long other : new long[] {MOM, DAD, SEOYEON, NEIGHBOR}) {
            assertThat(get(other, uri)).hasStatus(404).bodyText().doesNotContain(BODY);
            assertThat(get(other, "/api/memo")).bodyJson().extractingPath("$.entries").asArray().isEmpty();
            assertThat(put(other, uri, edit)).hasStatus(404).bodyText().doesNotContain(BODY);
            assertThat(delete(other, uri)).hasStatus(204);
        }
        assertThat(mvc.get().uri(uri)).hasStatus(401);

        assertThat(get(MINJUN, uri)).hasStatusOk().bodyJson().extractingPath("$.body").isEqualTo(BODY);
        assertThat(put(MINJUN, uri, "{\"version\": 0, \"body\": \"이제 괜찮다\"}")).hasStatusOk()
                .bodyJson().extractingPath("$.body").isEqualTo("이제 괜찮다");
        assertThat(delete(MINJUN, uri)).hasStatus(204);
        assertThat(get(MINJUN, uri)).hasStatus(404);
        assertThat(count("memo")).isZero();
    }

    @Test
    void 내용은_1자부터_2000자까지다() {
        String json = "{\"idempotencyKey\": \"%s\", \"body\": \"%s\"}";
        long id = write(MOM);
        for (String body : new String[] {"", " \\n ", "가".repeat(2001)}) {
            assertThat(post(MOM, "/api/memo", json.formatted(UUID.randomUUID(), body))).hasStatus(400);
            assertThat(put(MOM, "/api/memo/" + id, "{\"version\": 0, \"body\": \"%s\"}".formatted(body))).hasStatus(400);
        }
        assertThat(put(MOM, "/api/memo/" + id, "{\"body\": \"버전 없이\"}")).hasStatus(400);
        assertThat(count("memo")).isEqualTo(1);
        assertThat(post(MOM, "/api/memo", json.formatted(UUID.randomUUID(), "가".repeat(2000)))).hasStatusOk();
    }

    @RepeatedTest(10)
    void 같은_키로_동시에_저장해도_메모는_하나고_둘_다_같은_메모를_받는다() throws Exception {
        Member mom = member(MOM);
        MemoWrite cmd = new MemoWrite(UUID.randomUUID(), BODY);

        var results = together(() -> service.submit(mom, cmd), () -> service.submit(mom, cmd));

        assertThat(results.get(0).resultNow().id()).isEqualTo(results.get(1).resultNow().id());
        assertThat(count("memo")).isEqualTo(1);
    }

    @Test
    void 다른_사람이_같은_키를_보내도_그_메모를_돌려주지_않는다() {
        MemoWrite cmd = new MemoWrite(UUID.randomUUID(), BODY);
        service.submit(member(MINJUN), cmd);

        assertThatThrownBy(() -> service.submit(member(MOM), cmd))
                .isInstanceOf(DomainException.class).hasMessageNotContaining(BODY);
    }

    @RepeatedTest(10)
    void 두_기기에서_동시에_고치면_하나만_남고_다른_쪽은_알게_된다() throws Exception {
        Member mom = member(MOM);
        long id = write(MOM);

        var results = together(() -> service.edit(mom, id, new MemoEdit(0, "폰에서 고침")),
                () -> service.edit(mom, id, new MemoEdit(0, "컴퓨터에서 고침")));

        var saved = results.stream().filter(r -> r.state() == Future.State.SUCCESS).map(Future::resultNow).toList();
        assertThat(saved).hasSize(1);
        assertThat(service.get(mom, id)).isEqualTo(saved.getFirst());
    }

    @Test
    void 답을_못_받아_같은_내용으로_다시_고치면_거절하지_않는다() {
        Member mom = member(MOM);
        long id = write(MOM);
        MemoEdit cmd = new MemoEdit(0, "고친 글");

        assertThat(service.edit(mom, id, cmd)).isEqualTo(service.edit(mom, id, cmd));
        assertThatThrownBy(() -> service.edit(mom, id, new MemoEdit(0, "옛 글을 보고 고침"))).isInstanceOf(DomainException.class);
        assertThat(service.get(mom, id).body()).isEqualTo("고친 글");
    }

    @Test
    void 목록은_최근_것부터_30개씩_빠짐없이_이어진다() {
        List<Long> written = IntStream.range(0, 31).mapToObj(i -> write(MOM)).toList();
        Member mom = member(MOM);

        var page = service.list(mom, Long.MAX_VALUE);
        assertThat(page.entries()).extracting(MemoView::id).containsExactlyElementsOf(written.reversed().subList(0, 30));
        assertThat(page.hasMore()).isTrue();

        var next = service.list(mom, page.entries().getLast().id());
        assertThat(next.entries()).extracting(MemoView::id).containsExactly(written.getFirst());
        assertThat(next.hasMore()).isFalse();
    }
}
