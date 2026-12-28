package com.family.app.letter;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(readOnly = true)
class LetterReader {

    enum Box { RECEIVED, SENT }

    record LetterPage(List<LetterSummary> letters, boolean hasMore) {
    }

    record Unread(int count, List<String> senders) {
    }

    private static final int PAGE_SIZE = 30;

    private final LetterRepository letters;
    private final Clock clock;

    LetterReader(LetterRepository letters, Clock clock) {
        this.letters = letters;
        this.clock = clock;
    }

    LetterPage list(Member me, Box box, long before) {
        Limit oneMore = Limit.of(PAGE_SIZE + 1);
        List<Letter> found = switch (box) {
            case RECEIVED -> received(me, before, oneMore);
            case SENT -> letters.findBySenderIdAndIdLessThanOrderByIdDesc(me.getId(), before, oneMore);
        };
        return new LetterPage(found.stream().limit(PAGE_SIZE).map(l -> LetterSummary.of(l, me)).toList(),
                found.size() > PAGE_SIZE);
    }

    /** before가 처음 값이면 지금까지 도착한 것부터, 아니면 그 편지보다 먼저 도착한 것부터 준다. */
    private List<Letter> received(Member me, long before, Limit limit) {
        Instant now = clock.instant();
        Instant until = before == Long.MAX_VALUE ? now : letters.findArrival(before, me.getId(), now).orElse(Instant.EPOCH);
        return letters.findReceived(me.getId(), until, before, limit);
    }

    /** 읽음으로 바꾸지 않는다. 읽음은 markRead로 따로 남긴다. */
    LetterView get(Member me, Long id) {
        return letters.findById(id).filter(l -> l.isReadableBy(me, clock.instant())).map(l -> LetterView.of(l, me))
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "편지를 찾을 수 없어요."));
    }

    Optional<LetterView> findByKey(Member me, UUID idempotencyKey) {
        return letters.findByIdempotencyKey(idempotencyKey.toString()).map(l -> LetterView.of(l, me));
    }

    Unread unread(Member me) {
        List<String> senders = letters.findUnreadSenders(me.getId(), clock.instant());
        return new Unread(senders.size(), senders.stream().distinct().toList());
    }

    /** 받은 사람이 봉투를 열었다고 남긴다. 받지 않은 편지면 아무 일도 하지 않는다. */
    @Transactional
    void markRead(Member me, Long id) {
        letters.markRead(id, me.getId(), clock.instant());
    }
}
