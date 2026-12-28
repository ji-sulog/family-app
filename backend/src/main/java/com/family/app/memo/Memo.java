package com.family.app.memo;

import java.time.Instant;
import java.util.UUID;

import com.family.app.member.Member;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** 나만 보는 글. 편지와 달리 받는 사람이 없어서 고치고 지울 수 있다. */
@Entity
class Memo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long memberId;
    private String body;
    private int version;
    @JdbcTypeCode(SqlTypes.CHAR)
    private String idempotencyKey;
    private Instant writtenAt;

    protected Memo() {
    }

    Memo(Member writer, String body, UUID idempotencyKey, Instant now) {
        this.memberId = writer.getId();
        this.body = body;
        this.idempotencyKey = idempotencyKey.toString();
        this.writtenAt = now;
    }

    /** 살림지기인지는 보지 않는다. */
    boolean isWrittenBy(Member member) {
        return memberId.equals(member.getId());
    }

    Long getId() {
        return id;
    }

    String getBody() {
        return body;
    }

    int getVersion() {
        return version;
    }

    Instant getWrittenAt() {
        return writtenAt;
    }
}
