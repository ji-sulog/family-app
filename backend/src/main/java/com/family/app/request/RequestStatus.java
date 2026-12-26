package com.family.app.request;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;

public enum RequestStatus {

    PENDING, APPROVED, REJECTED,
    /** 올린 사람이 거뒀다. 결재의 회수다. */
    WITHDRAWN;

    /** 대기에서 승인, 반려, 거둠으로만 바뀐다. 끝난 요청은 어떤 상태로도 바뀌지 않는다. */
    RequestStatus changeTo(RequestStatus next) {
        requirePending();
        if (next == PENDING) {
            throw new IllegalArgumentException("대기 상태로는 바꿀 수 없다");
        }
        return next;
    }

    /** 고쳐서 다시 올릴 수 있는 상태 */
    boolean canRetry() {
        return this == REJECTED || this == WITHDRAWN;
    }

    void requirePending() {
        if (this != PENDING) {
            throw new DomainException(Kind.CONFLICT, this == WITHDRAWN ? "올린 사람이 거둔 요청이에요." : "이미 결정이 끝난 요청이에요.");
        }
    }
}
