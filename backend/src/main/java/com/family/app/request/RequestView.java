package com.family.app.request;

import java.time.Instant;
import java.util.List;

public record RequestView(Long id, RequestType type, String title, String reason, RequestStatus status,
        Long requesterId, String requesterName, Long previousRequestId, Instant createdAt,
        Long amount, Instant neededBy, List<ApproverView> approvers) {

    public record ApproverView(Long memberId, String name, Decision decision, String comment, Instant decidedAt) {
    }

    static RequestView of(FamilyRequest r) {
        AllowanceRequest allowance = r.getAllowance();
        return new RequestView(r.getId(), r.getType(), r.getTitle(), r.getReason(), r.getStatus(),
                r.getRequester().getId(), r.getRequester().getName(), r.getPreviousRequestId(), r.getCreatedAt(),
                allowance == null ? null : allowance.getAmount(),
                allowance == null ? null : allowance.getNeededBy(),
                r.getApprovers().stream()
                        .map(a -> new ApproverView(a.getMember().getId(), a.getMember().getName(),
                                a.getDecision(), a.getComment(), a.getDecidedAt()))
                        .toList());
    }
}
