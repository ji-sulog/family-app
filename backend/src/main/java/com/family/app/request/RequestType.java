package com.family.app.request;

import java.util.List;

/** 요청 종류와 승인 조건. */
public enum RequestType {

    /** 살림지기 중 한 명이 승인하면 끝난다. */
    ALLOWANCE(false),
    /** 살림지기 중 한 명이 승인하면 끝난다. */
    VISIBILITY(false),
    /** 고른 사람이 모두 승인해야 한다. */
    AGENDA(true),
    /** 가구 탈퇴. 다른 살림지기가 모두 승인해야 한다. */
    CLOSURE(true);

    private final boolean needsEveryone;

    RequestType(boolean needsEveryone) {
        this.needsEveryone = needsEveryone;
    }

    boolean isApprovedBy(List<RequestApprover> approvers) {
        return needsEveryone
                ? approvers.stream().allMatch(RequestApprover::hasApproved)
                : approvers.stream().anyMatch(RequestApprover::hasApproved);
    }
}
