package com.family.app.letter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;
import com.family.app.push.Notice;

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
    /** 이때부터 받은 사람에게 보인다. 예약하지 않았으면 보낸 때와 같다. */
    private Instant arrivesAt;
    /** 도착했다고 알렸는지. 예약한 편지는 LetterDelivery가 바꾼다. */
    private boolean notified;
    @OneToMany(mappedBy = "letter", cascade = CascadeType.PERSIST)
    private List<LetterRecipient> recipients = new ArrayList<>();

    protected Letter() {
    }

    /** @param arriveOn 도착할 날. null이면 바로 도착한다. */
    Letter(Member sender, List<Member> recipients, String body, LocalDate arriveOn, UUID idempotencyKey, ZonedDateTime now) {
        if (recipients.isEmpty()) {
            throw new DomainException(Kind.INVALID, "받는 사람을 골라주세요.");
        }
        if (recipients.stream().anyMatch(r -> !r.isSameFamily(sender))) {
            throw new DomainException(Kind.INVALID, "우리 가족에게만 보낼 수 있어요.");
        }
        if (recipients.size() > 1 && recipients.stream().anyMatch(r -> r.getId().equals(sender.getId()))) {
            throw new DomainException(Kind.INVALID, "나에게 쓰는 편지는 나만 받을 수 있어요.");
        }
        if (recipients.stream().anyMatch(r -> !r.hasJoined())) {
            throw new DomainException(Kind.INVALID, "아직 들어오지 않은 가족에게는 보낼 수 없어요.");
        }
        this.sender = sender;
        this.body = body;
        this.idempotencyKey = idempotencyKey.toString();
        this.sentAt = now.toInstant();
        this.arrivesAt = arriveOn == null ? sentAt : morningOf(arriveOn, now);
        this.notified = arriveOn == null;
        recipients.forEach(member -> this.recipients.add(new LetterRecipient(this, member)));
    }

    /** 그날 아침 8시. 잘못 적은 연도 때문에 못 받는 편지가 생기지 않게 1년까지만 받는다. */
    private static Instant morningOf(LocalDate day, ZonedDateTime now) {
        LocalDate today = now.toLocalDate();
        if (!day.isAfter(today) || day.isAfter(today.plusYears(1))) {
            throw new DomainException(Kind.INVALID, "도착할 날은 내일부터 1년 안에서 골라주세요.");
        }
        return day.atTime(8, 0).atZone(now.getZone()).toInstant();
    }

    /** 답장은 받은 사람만 하고, 원래 보낸 사람에게만 간다. */
    Letter reply(Member from, String body, LocalDate arriveOn, UUID idempotencyKey, ZonedDateTime now) {
        if (!hasArrivedFor(from, now.toInstant())) {
            throw notReceived();
        }
        Letter reply = new Letter(from, List.of(sender), body, arriveOn, idempotencyKey, now);
        reply.replyToId = id;
        return reply;
    }

    /** 없는 편지와 받지 않은 편지에 같은 말로 답한다. 말이 다르면 그런 편지가 있다는 것을 알려준다. */
    static DomainException notReceived() {
        return new DomainException(Kind.INVALID, "받은 편지에만 답장할 수 있어요.");
    }

    /** 가족인지, 살림지기인지는 보지 않는다. 나에게 쓴 편지는 나도 도착해야 읽는다. */
    boolean isReadableBy(Member member, Instant now) {
        return hasArrivedFor(member, now) || isSentBy(member) && !isReceivedBy(member);
    }

    private boolean hasArrivedFor(Member member, Instant now) {
        return isReceivedBy(member) && !arrivesAt.isAfter(now);
    }

    /** 잠금 화면에 보일 수 있으므로 누가 보냈는지만 알린다. */
    Notice notice() {
        return new Notice(recipients.stream().map(r -> r.getMember().getId()).toList(),
                isReceivedBy(sender) ? "나에게 쓴 편지가 도착했어요" : sender.getName() + ": 편지를 보냈어요", "/letters");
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

    public Instant getArrivesAt() {
        return arrivesAt;
    }

    boolean isNotified() {
        return notified;
    }

    public List<LetterRecipient> getRecipients() {
        return recipients;
    }
}
