package com.family.app.auth;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import org.springframework.data.domain.Persistable;

/** 아이디와 비밀번호. 가족을 만든 부모에게만 있고, 나머지는 초대 링크로 들어온다. */
@Entity
class Account implements Persistable<Long> {

    @Id
    private Long memberId;
    private String loginId;
    private String passwordHash;
    private int failedCount;
    private Instant lockedUntil;

    protected Account() {
    }

    Account(Long memberId, String loginId, String passwordHash) {
        this.memberId = memberId;
        this.loginId = loginId;
        this.passwordHash = passwordHash;
    }

    boolean isLocked(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    Long getMemberId() {
        return memberId;
    }

    String getPasswordHash() {
        return passwordHash;
    }

    int getFailedCount() {
        return failedCount;
    }

    @Override
    public Long getId() {
        return memberId;
    }

    /** 새로 만들 때만 save한다. 고칠 때는 아래 저장소의 UPDATE를 쓴다. */
    @Override
    public boolean isNew() {
        return true;
    }
}
