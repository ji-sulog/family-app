package com.family.app.admin;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** 관리자 로그인을 틀린 횟수. 줄은 하나이고, AdminLockRepository의 UPDATE로만 바꾼다. */
@Entity
class AdminLock {

    @Id
    private Short id;
    private int failedCount;
    private Instant lockedUntil;

    protected AdminLock() {
    }
}
