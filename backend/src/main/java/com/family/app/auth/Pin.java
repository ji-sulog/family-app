package com.family.app.auth;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** 앱을 다시 열 때 묻는 숫자 4자리. */
@Entity
class Pin {

    static final int MAX_TRIES = 5;

    @Id
    private Long memberId;
    private String pinHash;
    private int failedCount;

    protected Pin() {
    }

    String getPinHash() {
        return pinHash;
    }

    int triesLeft() {
        return MAX_TRIES - failedCount;
    }
}
