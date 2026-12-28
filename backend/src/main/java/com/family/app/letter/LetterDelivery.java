package com.family.app.letter;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 예약한 편지가 도착하면 알린다. 읽을 수 있는지는 도착 시각으로 정하므로, 이 일이 늦어도 편지는 제때 보인다. */
@Component
class LetterDelivery {

    private final JdbcClient jdbc;
    private final LetterRepository letters;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    LetterDelivery(JdbcClient jdbc, LetterRepository letters, ApplicationEventPublisher events, Clock clock) {
        this.jdbc = jdbc;
        this.letters = letters;
        this.events = events;
        this.clock = clock;
    }

    /** 고르기와 표시를 UPDATE 하나로 한다. 서버 두 대가 동시에 돌아도 한 편지는 한쪽만 가져간다. */
    @Transactional
    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    void announceArrived() {
        List<Long> arrived = jdbc.sql("UPDATE letter SET notified = TRUE WHERE NOT notified AND arrives_at <= ? RETURNING id")
                .param(clock.instant().atOffset(ZoneOffset.UTC)).query(Long.class).list();
        letters.findAllById(arrived).forEach(letter -> events.publishEvent(letter.notice()));
    }
}
