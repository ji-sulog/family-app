package com.family.app.letter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;

/** 보낸 뒤에는 바뀌지 않는다. 바뀌는 것은 받은 사람이 처음 읽은 시각뿐이다. */
@Entity
public class Letter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    private Member sender;
    private Long replyToId;
    private String body;
    @JdbcTypeCode(SqlTypes.CHAR)
    private String idempotencyKey;
    private Instant sentAt;
    @OneToMany(mappedBy = "letter", cascade = CascadeType.PERSIST)
    private List<LetterRecipient> recipients = new ArrayList<>();

    protected Letter() {
    }

    Letter(Member sender, List<Member> recipients, String body, UUID idempotencyKey, Instant now) {
        if (recipients.isEmpty()) {
            throw new DomainException(Kind.INVALID, "받는 사람을 골라주세요.");
        }
        if (recipients.stream().anyMatch(r -> !r.isSameFamily(sender))) {
            throw new DomainException(Kind.INVALID, "우리 가족에게만 보낼 수 있어요.");
        }
        if (recipients.stream().anyMatch(r -> r.getId().equals(sender.getId()))) {
            throw new DomainException(Kind.INVALID, "나 말고 다른 가족을 골라주세요.");
        }
        if (recipients.stream().anyMatch(r -> !r.hasJoined())) {
            throw new DomainException(Kind.INVALID, "아직 들어오지 않은 가족에게는 보낼 수 없어요.");
        }
        this.sender = sender;
        this.body = body;
        this.idempotencyKey = idempotencyKey.toString();
        this.sentAt = now;
        recipients.forEach(member -> this.recipients.add(new LetterRecipient(this, member)));
    }

    /** 답장은 받은 사람만 하고, 원래 보낸 사람에게만 간다. */
    Letter reply(Member from, String body, UUID idempotencyKey, Instant now) {
        if (!isReceivedBy(from)) {
            throw notReceived();
        }
        Letter reply = new Letter(from, List.of(sender), body, idempotencyKey, now);
        reply.replyToId = id;
        return reply;
    }

    /** 없는 편지와 받지 않은 편지에 같은 말로 답한다. 말이 다르면 그런 편지가 있다는 것을 알려준다. */
    static DomainException notReceived() {
        return new DomainException(Kind.INVALID, "받은 편지에만 답장할 수 있어요.");
    }

    /** 가족인지, 살림지기인지는 보지 않는다. */
    boolean isReadableBy(Member member) {
        return isSentBy(member) || isReceivedBy(member);
    }

    boolean isSentBy(Member member) {
        return sender.getId().equals(member.getId());
    }

    private boolean isReceivedBy(Member member) {
        return recipients.stream().anyMatch(r -> r.isFor(member));
    }

    public Long getId() {
        return id;
    }

    public Member getSender() {
        return sender;
    }

    /** 답장이 아니면 null이다. */
    public Long getReplyToId() {
        return replyToId;
    }

    public String getBody() {
        return body;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public List<LetterRecipient> getRecipients() {
        return recipients;
    }
}
