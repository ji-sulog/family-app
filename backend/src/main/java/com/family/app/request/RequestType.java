package com.family.app.request;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.FamilyClosing;
import com.family.app.member.Member;

/** 요청 종류와 승인 조건. */
public enum RequestType {

    /** 살림지기 중 한 명이 승인하면 끝난다. */
    ALLOWANCE(false, "용돈 요청", Duration.ZERO),
    /** 살림지기 중 한 명이 승인하면 끝난다. */
    VISIBILITY(false, "살림 보기 요청", Duration.ZERO),
    /** 고른 사람이 모두 승인해야 한다. */
    AGENDA(true, "같이 정할 일", Duration.ZERO),
    /** 가구 탈퇴. 다른 살림지기가 모두 승인해야 한다. 되돌릴 수 없는 일이라 방금 링크로 들어온 사람은 정하지 못한다. */
    CLOSURE(true, "우리 집 탈퇴 요청", FamilyClosing.TRUST_AFTER);

    private final boolean needsEveryone;
    private final String label;
    private final Duration trustAfter;

    RequestType(boolean needsEveryone, String label, Duration trustAfter) {
        this.needsEveryone = needsEveryone;
        this.label = label;
        this.trustAfter = trustAfter;
    }

    /** 알림에 쓰는 이름. 잠금 화면에 보일 수 있어 요청의 제목 대신 쓴다. 모두 받침으로 끝난다. */
    String label() {
        return label;
    }

    /**
     * 올리거나 승인하려면 링크로 들어온 뒤 이만큼 지나야 한다. 살림지기가 다른 살림지기의 새 링크를 직접 열면
     * 혼자서 두 사람의 결정을 할 수 있기 때문이다. 그 사이 로그아웃된 본인이 알아챈다.
     */
    void requireTrusted(Member member, Instant now) {
        if (trustAfter.isPositive() && member.getJoinedAt().plus(trustAfter).isAfter(now)) {
            throw new DomainException(Kind.FORBIDDEN,
                    "초대 링크로 들어온 지 %d일이 지나야 %s을 올리거나 승인할 수 있어요. 거절은 지금도 할 수 있어요.".formatted(trustAfter.toDays(), label));
        }
    }

    boolean isApprovedBy(List<RequestApprover> approvers) {
        return needsEveryone
                ? approvers.stream().allMatch(RequestApprover::hasApproved)
                : approvers.stream().anyMatch(RequestApprover::hasApproved);
    }
}
