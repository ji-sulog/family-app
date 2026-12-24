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

    protected Invitation() {
    }

    Long getMemberId() {
        return memberId;
    }

    boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }
}
