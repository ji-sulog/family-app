package com.family.app.auth;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
class Invitation {

    @Id
    private Long memberId;
    @JdbcTypeCode(SqlTypes.CHAR)
    private String codeHash;
    private Instant expiresAt;
    /** 만든 살림지기. 가족이 아닌 운영자가 만들었으면 null이다. */
    private Long issuedBy;

    protected Invitation() {
    }

    Long getMemberId() {
        return memberId;
    }

    Instant getExpiresAt() {
        return expiresAt;
    }

    Long getIssuedBy() {
        return issuedBy;
    }

    boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }
}
