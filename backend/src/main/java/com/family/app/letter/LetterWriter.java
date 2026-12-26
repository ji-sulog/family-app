package com.family.app.letter;

import java.time.Clock;
import java.util.List;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;
import com.family.app.push.Notice;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 편지 저장만 맡는다. 제약 위반으로 롤백돼도 호출한 쪽(LetterService)은 이어서 조회할 수 있다. */
@Component
class LetterWriter {

    private final LetterRepository letters;
    private final MemberRepository members;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    LetterWriter(LetterRepository letters, MemberRepository members, ApplicationEventPublisher events, Clock clock) {
        this.letters = letters;
        this.members = members;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    LetterView save(Member sender, LetterSend cmd) {
        Letter letter = letters.saveAndFlush(cmd.replyToId() == null ? write(sender, cmd) : reply(sender, cmd));
        events.publishEvent(new Notice(letter.getRecipients().stream().map(r -> r.getMember().getId()).toList(),
                sender.getName() + ": 편지를 보냈어요", "/letters"));
        return LetterView.of(letter, sender);
    }

    private Letter write(Member sender, LetterSend cmd) {
        List<Member> recipients = members.findAllById(cmd.recipientIds());
        if (recipients.size() != cmd.recipientIds().size()) {
            throw new DomainException(Kind.INVALID, "우리 가족에게만 보낼 수 있어요.");
        }
        return new Letter(sender, recipients, cmd.body(), cmd.idempotencyKey(), clock.instant());
    }

    private Letter reply(Member sender, LetterSend cmd) {
        if (!cmd.recipientIds().isEmpty()) {
            throw new DomainException(Kind.INVALID, "답장은 편지를 보낸 사람에게만 갈 수 있어요.");
        }
        return letters.findById(cmd.replyToId()).orElseThrow(Letter::notReceived)
                .reply(sender, cmd.body(), cmd.idempotencyKey(), clock.instant());
    }
}
