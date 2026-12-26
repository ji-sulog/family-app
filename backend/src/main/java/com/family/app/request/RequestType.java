package com.family.app.request;

import java.util.List;

/** 요청 종류와 승인 조건. */
public enum RequestType {

    /** 살림지기 중 한 명이 승인하면 끝난다. */
    ALLOWANCE(false, "용돈 요청"),
    /** 살림지기 중 한 명이 승인하면 끝난다. */
    VISIBILITY(false, "살림 보기 요청"),
    /** 고른 사람이 모두 승인해야 한다. */
    AGENDA(true, "같이 정할 일"),
    /** 가구 탈퇴. 다른 살림지기가 모두 승인해야 한다. */
    CLOSURE(true, "우리 집 탈퇴 요청");

    private final boolean needsEveryone;
    private final String label;

    RequestType(boolean needsEveryone, String label) {
        this.needsEveryone = needsEveryone;
        this.label = label;
    }

    /** 알림에 쓰는 이름. 잠금 화면에 보일 수 있어 요청의 제목 대신 쓴다. 모두 받침으로 끝난다. */
    String label() {
        return label;
    }

    boolean isApprovedBy(List<RequestApprover> approvers) {
        return needsEveryone
                ? approvers.stream().allMatch(RequestApprover::hasApproved)
                : approvers.stream().anyMatch(RequestApprover::hasApproved);
    }
}
