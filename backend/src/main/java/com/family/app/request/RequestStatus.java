package com.family.app.request;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;

public enum RequestStatus {

    PENDING, APPROVED, REJECTED;

    /** 대기에서 승인 또는 반려로만 바뀐다. 끝난 요청은 어떤 상태로도 바뀌지 않는다. */
    RequestStatus changeTo(RequestStatus next) {
        requirePending();
        if (next == PENDING) {
            throw new IllegalArgumentException("대기 상태로는 바꿀 수 없다");
        }
        return next;
    }

    void requirePending() {
        if (this != PENDING) {
            throw new DomainException(Kind.CONFLICT, "이미 결정이 끝난 요청이에요.");
        }
    }
}
