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
