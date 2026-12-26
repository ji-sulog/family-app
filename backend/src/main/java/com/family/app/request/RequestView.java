package com.family.app.request;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import com.family.app.member.Member;

/** @param newResult 끝났는데 올린 사람이 아직 결과를 열어보지 않았으면 true. 올린 사람에게만 알려준다. */
public record RequestView(Long id, RequestType type, String title, String reason, RequestStatus status,
        Long requesterId, String requesterName, Long previousRequestId, Instant createdAt,
        Long amount, Instant neededBy, List<ApproverView> approvers, boolean openToFamily, boolean newResult) {

    public record ApproverView(Long memberId, String name, Decision decision, String comment, Instant decidedAt) {
    }

    static RequestView of(FamilyRequest r, Member viewer) {
        return of(r, r.hasNewResultFor(viewer));
    }

    static RequestView of(FamilyRequest r, boolean newResult) {
        AllowanceRequest allowance = r.getAllowance();
        return new RequestView(r.getId(), r.getType(), r.getTitle(), r.getReason(), r.getStatus(),
                r.getRequester().getId(), r.getRequester().getName(), r.getPreviousRequestId(), r.getCreatedAt(),
                allowance == null ? null : allowance.getAmount(),
                allowance == null ? null : allowance.getNeededBy(),
                // 결정할 때마다 결재란의 칸 순서가 바뀌지 않게 한다
                r.getApprovers().stream()
                        .sorted(Comparator.comparing(a -> a.getMember().getId()))
                        .map(a -> new ApproverView(a.getMember().getId(), a.getMember().getName(),
                                a.getDecision(), a.getComment(), a.getDecidedAt()))
                        .toList(),
                r.isOpenToFamily(), newResult);
    }
}
