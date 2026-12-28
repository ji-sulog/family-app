package com.family.app.letter;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import com.family.app.member.Member;

/** 목록의 봉투. 열어야 읽을 수 있으므로 내용은 넣지 않는다. */
public record LetterSummary(Long id, Long senderId, String senderName, Long replyToId, Instant sentAt, Instant arrivesAt,
        List<RecipientView> recipients) {

    /** @param readAt 보낸 사람은 모두의 것을, 받은 사람은 자기 것만 본다. 그 밖에는 null이다. */
    public record RecipientView(Long memberId, String name, Instant readAt) {
    }

    static LetterSummary of(Letter letter, Member viewer) {
        return new LetterSummary(letter.getId(), letter.getSender().getId(), letter.getSender().getName(),
                letter.getReplyToId(), letter.getSentAt(), letter.getArrivesAt(),
                letter.getRecipients().stream()
                        .sorted(Comparator.comparing(r -> r.getMember().getId()))
                        .map(r -> new RecipientView(r.getMember().getId(), r.getMember().getName(),
                                letter.isSentBy(viewer) || r.isFor(viewer) ? r.getReadAt() : null))
                        .toList());
    }
}
