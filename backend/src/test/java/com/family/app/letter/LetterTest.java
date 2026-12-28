package com.family.app.letter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import com.family.app.IntegrationTest;
import com.family.app.common.DomainException;
import com.family.app.member.Member;
import com.family.app.push.Notice;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@RecordApplicationEvents
class LetterTest extends IntegrationTest {

    static final String BODY = "말로 하기 어려워서 적어요";

    @Autowired
    LetterService service;
    @Autowired
    LetterReader reader;
    @Autowired
    LetterDelivery delivery;
    @Autowired
    ApplicationEvents events;

    static LetterSend letter(UUID key, Long... to) {
        return new LetterSend(key, BODY, Set.of(to), null, null);
    }

    long send(long from, Long... to) {
        return service.submit(member(from), letter(UUID.randomUUID(), to)).envelope().id();
    }

    LetterView reply(long from, Long letterId, Long... to) {
        return service.submit(member(from), new LetterSend(UUID.randomUUID(), "답장", Set.of(to), letterId, null));
    }

    static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Seoul"));
    }

    long schedule(long from, LocalDate arriveOn, Long... to) {
        return service.submit(member(from), new LetterSend(UUID.randomUUID(), BODY, Set.of(to), null, arriveOn)).envelope().id();
    }

    /** 시계를 돌리는 대신 도착할 때를 앞당긴다. */
    void arrive(long id) {
        jdbc.update("UPDATE letter SET arrives_at = now() - interval '1 second' WHERE id = ?", id);
    }

    Instant readAt(long letterId, long memberId) {
        return jdbc.queryForObject("SELECT read_at FROM letter_recipient WHERE letter_id = ? AND member_id = ?",
                (rs, i) -> rs.getTimestamp(1) == null ? null : rs.getTimestamp(1).toInstant(), letterId, memberId);
    }

    @Test
    void 보낸_사람과_받은_사람만_읽고_살림지기와_다른_가족에게는_없는_편지다() {
        long id = send(MINJUN, SEOYEON);

        for (long reader : new long[] {MINJUN, SEOYEON}) {
            assertThat(get(reader, "/api/letters/" + id)).hasStatusOk().bodyJson()
                    .hasPathSatisfying("$.id", v -> v.assertThat().isEqualTo((int) id))
                    .hasPathSatisfying("$.senderName", v -> v.assertThat().isEqualTo("민준"))
                    .hasPathSatisfying("$.body", v -> v.assertThat().isEqualTo(BODY));
        }
        for (long stranger : new long[] {MOM, DAD, NEIGHBOR}) {
            assertThat(get(stranger, "/api/letters/" + id)).hasStatus(404);
            assertThat(get(stranger, "/api/letters?box=RECEIVED")).bodyJson().extractingPath("$.letters").asArray().isEmpty();
            assertThat(get(stranger, "/api/letters?box=SENT")).bodyJson().extractingPath("$.letters").asArray().isEmpty();
            assertThat(post(stranger, "/api/letters/" + id + "/read", "")).hasStatus(204);
        }
        assertThat(readAt(id, SEOYEON)).isNull();
        assertThat(mvc.get().uri("/api/letters/" + id)).hasStatus(401);
    }

    @Test
    void 다른_가족이나_없는_사람이나_아직_들어오지_않은_사람에게는_보낼_수_없다() {
        jdbc.update("INSERT INTO member (id, family_id, role, name) VALUES (100, 1, 'KEEPER', '할머니')");

        // 나에게는 보낼 수 있지만 가족과 함께 고를 수는 없다
        for (Long wrong : new Long[] {NEIGHBOR, MOM, 999L, 100L}) {
            assertThatThrownBy(() -> send(MOM, DAD, wrong)).isInstanceOf(DomainException.class);
        }
        assertThatThrownBy(() -> send(MOM)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> send(MOM, MOM, DAD)).hasMessage("나에게 쓰는 편지는 나만 받을 수 있어요.");
        assertThat(count("letter")).isZero();
    }

    @Test
    void 나에게_쓴_편지는_다른_편지처럼_도착하고_가족에게는_없는_편지다() {
        long id = send(MINJUN, MINJUN);

        assertThat(events.stream(Notice.class)).containsExactly(new Notice(List.of(MINJUN), "나에게 쓴 편지가 도착했어요", "/letters"));
        assertThat(get(MINJUN, "/api/letters/unread")).bodyJson().extractingPath("$.count").isEqualTo(1);
        assertThat(get(MINJUN, "/api/letters/" + id)).hasStatusOk().bodyJson().extractingPath("$.body").isEqualTo(BODY);
        assertThat(get(MOM, "/api/letters/" + id)).hasStatus(404);
    }

    @Test
    void 예약한_편지는_도착하기_전까지_받는_사람에게_없는_편지다() {
        long id = schedule(MOM, today().plusDays(1), DAD);
        String uri = "/api/letters/" + id;

        assertThat(get(DAD, uri)).hasStatus(404).bodyText().doesNotContain(BODY);
        assertThat(get(DAD, "/api/letters?box=RECEIVED")).bodyJson().extractingPath("$.letters").asArray().isEmpty();
        assertThat(get(DAD, "/api/letters/unread")).bodyJson().extractingPath("$.count").isEqualTo(0);
        assertThat(post(DAD, uri + "/read", "")).hasStatus(204);
        assertThat(readAt(id, DAD)).isNull();
        assertThatThrownBy(() -> reply(DAD, id)).hasMessage("받은 편지에만 답장할 수 있어요.");
        // 보낸 사람은 언제 도착하는지 보고, 가족에게 쓴 것은 다시 읽을 수 있다
        assertThat(get(MOM, uri)).bodyJson().extractingPath("$.arrivesAt")
                .isEqualTo(today().plusDays(1).atTime(8, 0).atZone(ZoneId.of("Asia/Seoul")).toInstant().toString());

        arrive(id);

        assertThat(get(DAD, uri)).hasStatusOk();
        assertThat(get(DAD, "/api/letters/unread")).bodyJson().extractingPath("$.count").isEqualTo(1);
        assertThat(post(DAD, uri + "/read", "")).hasStatus(204);
        assertThat(readAt(id, DAD)).isNotNull();
    }

    @Test
    void 나에게_예약한_편지는_나도_도착해야_읽는다() {
        long id = schedule(MOM, today().plusYears(1), MOM);

        assertThat(get(MOM, "/api/letters/" + id)).hasStatus(404).bodyText().doesNotContain(BODY);
        assertThat(get(MOM, "/api/letters?box=SENT")).bodyJson().extractingPath("$.letters[0].id").isEqualTo((int) id);
        arrive(id);
        assertThat(get(MOM, "/api/letters/" + id)).hasStatusOk();
    }

    @Test
    void 도착할_날은_내일부터_1년까지다() {
        for (LocalDate wrong : new LocalDate[] {today().minusDays(1), today(), today().plusYears(1).plusDays(1)}) {
            assertThatThrownBy(() -> schedule(MOM, wrong, DAD)).hasMessage("도착할 날은 내일부터 1년 안에서 골라주세요.");
        }
        assertThat(count("letter")).isZero();
    }

    @RepeatedTest(5)
    void 도착_알림은_도착한_뒤에_한_번만_나간다() throws Exception {
        long id = schedule(MOM, today().plusDays(1), DAD, MINJUN);
        delivery.announceArrived();
        assertThat(events.stream(Notice.class)).isEmpty();
        arrive(id);

        // 서버 두 대가 동시에 찾아도 한쪽만 알린다
        Callable<Integer> announce = () -> {
            delivery.announceArrived();
            return 1;
        };
        assertThat(together(announce, announce)).allMatch(r -> r.state() == Future.State.SUCCESS);

        assertThat(events.stream(Notice.class)).singleElement().satisfies(n -> {
            assertThat(n.memberIds()).containsExactlyInAnyOrder(DAD, MINJUN);
            assertThat(n.text()).isEqualTo("엄마: 편지를 보냈어요");
        });
    }

    @Test
    void 받은_편지는_쓴_순서가_아니라_도착한_순서로_이어진다() {
        long early = schedule(MOM, today().plusDays(1), DAD);
        List<Long> later = IntStream.range(0, 30).mapToObj(i -> send(MOM, DAD)).toList();
        arrive(early);
        jdbc.update("UPDATE letter SET arrives_at = now() - interval '1 hour' WHERE id <> ?", early);
        Member dad = member(DAD);

        var page = reader.list(dad, LetterReader.Box.RECEIVED, Long.MAX_VALUE);
        assertThat(page.letters().getFirst().id()).isEqualTo(early);
        assertThat(page.hasMore()).isTrue();
        var next = reader.list(dad, LetterReader.Box.RECEIVED, page.letters().getLast().id());
        assertThat(next.letters()).extracting(LetterSummary::id).containsExactly(later.getFirst());
    }

    @Test
    void 내용은_1자부터_2000자까지고_줄바꿈도_그대로_남는다() {
        String json = """
                {"idempotencyKey": "%s", "body": "%s", "recipientIds": [2]}
                """;
        for (String body : new String[] {"", " \\n ", "가".repeat(2001)}) {
            assertThat(post(MOM, "/api/letters", json.formatted(UUID.randomUUID(), body))).hasStatus(400);
        }
        assertThat(count("letter")).isZero();
        assertThat(post(MOM, "/api/letters", json.formatted(UUID.randomUUID(), "가".repeat(2000)))).hasStatusOk();
        assertThat(post(MOM, "/api/letters", json.formatted(UUID.randomUUID(), "여보\\n고마워"))).hasStatusOk()
                .bodyJson().extractingPath("$.body").isEqualTo("여보\n고마워");
    }

    @RepeatedTest(10)
    void 같은_키로_동시에_보내도_편지는_한_통이고_둘_다_같은_편지를_받는다() throws Exception {
        Member mom = member(MOM);
        LetterSend cmd = letter(UUID.randomUUID(), DAD, MINJUN);

        var results = together(() -> service.submit(mom, cmd), () -> service.submit(mom, cmd));

        assertThat(results.get(0).resultNow().envelope().id()).isEqualTo(results.get(1).resultNow().envelope().id());
        assertThat(count("letter")).isEqualTo(1);
        assertThat(count("letter_recipient")).isEqualTo(2);
    }

    @Test
    void 다른_사람이_같은_키를_보내면_받은_사람이라도_그_편지를_돌려주지_않는다() {
        UUID key = UUID.randomUUID();
        service.submit(member(MINJUN), letter(key, SEOYEON));

        for (long other : new long[] {DAD, SEOYEON}) {
            assertThatThrownBy(() -> service.submit(member(other), letter(key, MOM)))
                    .isInstanceOf(DomainException.class).hasMessageNotContaining(BODY);
        }
    }

    @RepeatedTest(10)
    void 두_기기에서_동시에_열거나_다시_열어도_처음_시각이_남는다() throws Exception {
        long id = send(MOM, DAD, MINJUN);
        Member dad = member(DAD);
        Callable<Instant> open = () -> {
            reader.markRead(dad, id);
            return readAt(id, DAD);
        };

        var results = together(open, open);

        Instant first = readAt(id, DAD);
        assertThat(first).isNotNull();
        assertThat(results).extracting(Future::resultNow).containsOnly(first);
        reader.markRead(dad, id);
        assertThat(readAt(id, DAD)).isEqualTo(first);
        assertThat(readAt(id, MINJUN)).isNull();
    }

    @Test
    void 조회만_해서는_읽음이_되지_않고_읽은_사람은_보낸_사람만_안다() {
        long id = send(MOM, DAD, MINJUN);
        String uri = "/api/letters/" + id;

        assertThat(get(DAD, uri)).hasStatusOk();
        assertThat(get(DAD, "/api/letters?box=RECEIVED")).hasStatusOk();
        assertThat(readAt(id, DAD)).isNull();

        assertThat(post(DAD, uri + "/read", "")).hasStatus(204);

        assertThat(get(MOM, uri)).bodyJson()
                .hasPathSatisfying("$.recipients[*].name", v -> v.assertThat().asArray().containsExactly("아빠", "민준"))
                .hasPathSatisfying("$.recipients[0].readAt", v -> v.assertThat().isNotNull())
                .hasPathSatisfying("$.recipients[1].readAt", v -> v.assertThat().isNull());
        assertThat(get(DAD, uri)).bodyJson().extractingPath("$.recipients[0].readAt").isNotNull();
        // 함께 받은 사람이 누구인지는 알지만, 읽었는지는 모른다
        assertThat(get(MINJUN, uri)).bodyJson()
                .hasPathSatisfying("$.recipients[0].name", v -> v.assertThat().isEqualTo("아빠"))
                .hasPathSatisfying("$.recipients[0].readAt", v -> v.assertThat().isNull());
    }

    @Test
    void 받은_사람만_답장하고_답장은_원래_보낸_사람에게만_간다() {
        long id = send(MOM, DAD, MINJUN);

        for (long wrong : new long[] {SEOYEON, NEIGHBOR, MOM}) {
            assertThatThrownBy(() -> reply(wrong, id)).isInstanceOf(DomainException.class)
                    .hasMessage("받은 편지에만 답장할 수 있어요.");
        }
        // 없는 편지에도 같은 답을 해서 그런 편지가 있는지 알 수 없다
        assertThatThrownBy(() -> reply(SEOYEON, 999L)).hasMessage("받은 편지에만 답장할 수 있어요.");
        assertThatThrownBy(() -> reply(DAD, id, MINJUN)).isInstanceOf(DomainException.class);
        assertThat(count("letter")).isEqualTo(1);

        LetterSummary reply = reply(DAD, id).envelope();

        assertThat(reply.replyToId()).isEqualTo(id);
        assertThat(reply.recipients()).extracting(LetterSummary.RecipientView::memberId).containsExactly(MOM);
        assertThat(get(MINJUN, "/api/letters/" + reply.id())).hasStatus(404);
    }

    @Test
    void 목록과_안_읽은_수에는_편지_내용이_들어가지_않는다() {
        long first = send(MOM, MINJUN);
        send(DAD, MINJUN);
        send(MOM, MINJUN);

        assertThat(get(MINJUN, "/api/letters/unread")).hasStatusOk().bodyJson()
                .hasPathSatisfying("$.count", v -> v.assertThat().isEqualTo(3))
                .hasPathSatisfying("$.senders", v -> v.assertThat().asArray().containsExactly("엄마", "아빠"));
        for (var result : List.of(get(MINJUN, "/api/letters/unread"), get(MINJUN, "/api/letters?box=RECEIVED"),
                get(MOM, "/api/letters?box=SENT"))) {
            assertThat(result).hasStatusOk().bodyText().doesNotContain(BODY).doesNotContain("body");
        }

        assertThat(post(MINJUN, "/api/letters/" + first + "/read", "")).hasStatus(204);
        assertThat(get(MINJUN, "/api/letters/unread")).bodyJson().extractingPath("$.count").isEqualTo(2);
        assertThat(get(MOM, "/api/letters/unread")).bodyJson().extractingPath("$.count").isEqualTo(0);
    }

    @Test
    void 목록은_최근_것부터_30통씩_빠짐없이_이어진다() {
        List<Long> sent = IntStream.range(0, 31).mapToObj(i -> send(MOM, DAD)).toList();

        for (var box : LetterReader.Box.values()) {
            Member viewer = member(box == LetterReader.Box.SENT ? MOM : DAD);
            var page = reader.list(viewer, box, Long.MAX_VALUE);
            assertThat(page.letters()).extracting(LetterSummary::id).containsExactlyElementsOf(sent.reversed().subList(0, 30));
            assertThat(page.hasMore()).isTrue();

            var next = reader.list(viewer, box, page.letters().getLast().id());
            assertThat(next.letters()).extracting(LetterSummary::id).containsExactly(sent.getFirst());
            assertThat(next.hasMore()).isFalse();
        }
        assertThat(get(DAD, "/api/letters?box=RECEIVED&before=" + sent.getFirst())).bodyJson()
                .extractingPath("$.letters").asArray().isEmpty();
        assertThat(get(DAD, "/api/letters?box=ALL")).hasStatus(400);
    }
}
