package com.family.app.letter;

import java.io.Serializable;
import java.time.Instant;

import com.family.app.member.Member;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;

/** 받는 사람마다 한 줄. 결재의 수신함과 같다. */
@Entity
public class LetterRecipient {

    @Embeddable
    record Id(Long letterId, Long memberId) implements Serializable {
    }

    @EmbeddedId
    private Id id;
    @MapsId("letterId")
    @ManyToOne(fetch = FetchType.LAZY)
    private Letter letter;
    @MapsId("memberId")
    @ManyToOne(fetch = FetchType.LAZY)
    private Member member;
    /** 처음 시각이 남아야 해서 LetterRepository.markRead로만 바꾼다. */
    @Column(insertable = false, updatable = false)
    private Instant readAt;

    protected LetterRecipient() {
    }

    LetterRecipient(Letter letter, Member member) {
        this.id = new Id(null, member.getId());
        this.letter = letter;
        this.member = member;
    }

    boolean isFor(Member other) {
        return member.getId().equals(other.getId());
    }

    public Member getMember() {
        return member;
    }

    /** 아직 안 열었으면 null이다. */
    public Instant getReadAt() {
        return readAt;
    }
}
