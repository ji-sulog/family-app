package com.family.app.bulletin;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** 이미 정해진 일을 가족 모두에게 알리는 글. 결정이 없고, 고른 날이 지나면 홈에서 내려간다. */
@Entity
public class Bulletin {

    static final int MAX_DAYS = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long familyId;
    @ManyToOne(fetch = FetchType.LAZY)
    private Member author;
    private String body;
    private LocalDate showUntil;
    @JdbcTypeCode(SqlTypes.CHAR)
    private String idempotencyKey;
    private Instant postedAt;

    protected Bulletin() {
    }

    Bulletin(Member author, String body, LocalDate showUntil, UUID idempotencyKey, LocalDate today, Instant now) {
        if (showUntil.isBefore(today) || showUntil.isAfter(today.plusDays(MAX_DAYS))) {
            throw new DomainException(Kind.INVALID, "오늘부터 " + MAX_DAYS + "일 뒤까지 고를 수 있어요.");
        }
        this.familyId = author.getFamilyId();
        this.author = author;
        this.body = body;
        this.showUntil = showUntil;
        this.idempotencyKey = idempotencyKey.toString();
        this.postedAt = now;
    }

    boolean isVisibleTo(Member member) {
        return familyId.equals(member.getFamilyId());
    }

    boolean isWrittenBy(Member member) {
        return author.getId().equals(member.getId());
    }

    /** 살림지기도 내릴 수 있다. 구성원이 잘못 올린 공지를 바로 내릴 수 있어야 한다. */
    boolean isRemovableBy(Member member) {
        return isVisibleTo(member) && (member.isKeeper() || isWrittenBy(member));
    }

    /** 상태로 저장하지 않는다. 날짜로 알 수 있는 것을 따로 저장하면 둘이 어긋난다. */
    boolean isPast(LocalDate today) {
        return showUntil.isBefore(today);
    }

    public Long getId() {
        return id;
    }

    public Member getAuthor() {
        return author;
    }

    public String getBody() {
        return body;
    }

    public LocalDate getShowUntil() {
        return showUntil;
    }

    public Instant getPostedAt() {
        return postedAt;
    }
}
