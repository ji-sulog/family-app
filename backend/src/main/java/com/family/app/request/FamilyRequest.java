package com.family.app.request;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;

@Entity
public class FamilyRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long familyId;
    @ManyToOne(fetch = FetchType.LAZY)
    private Member requester;
    @Enumerated(EnumType.STRING)
    private RequestType type;
    private String title;
    private String reason;
    @Enumerated(EnumType.STRING)
    private RequestStatus status = RequestStatus.PENDING;
    private Long previousRequestId;
    @JdbcTypeCode(SqlTypes.CHAR)
    private String idempotencyKey;
    private Instant createdAt;
    /** 결재와 상관없는 값이라 FamilyRequestRepository.markResultSeen으로만 바꾼다. */
    @Column(insertable = false, updatable = false)
    private Instant resultSeenAt;
    @OneToMany(mappedBy = "request", cascade = CascadeType.PERSIST)
    private List<RequestApprover> approvers = new ArrayList<>();
    @OneToOne(mappedBy = "request", cascade = CascadeType.PERSIST)
    private AllowanceRequest allowance;

    protected FamilyRequest() {
    }

    private FamilyRequest(RequestType type, Member requester, List<Member> approvers, String title, String reason,
            FamilyRequest previous, UUID idempotencyKey, Instant now) {
        if (approvers.isEmpty()) {
            throw new DomainException(Kind.INVALID, "결정할 사람이 없어요.");
        }
        if (approvers.stream().anyMatch(a -> !a.isSameFamily(requester))) {
            throw new DomainException(Kind.INVALID, "우리 가족만 결정할 사람으로 고를 수 있어요.");
        }
        if (previous != null) {
            previous.requireRetryableBy(requester, type);
            this.previousRequestId = previous.id;
        }
        this.type = type;
        this.familyId = requester.getFamilyId();
        this.requester = requester;
        this.title = title;
        this.reason = reason;
        this.idempotencyKey = idempotencyKey.toString();
        this.createdAt = now;
        approvers.forEach(member -> this.approvers.add(new RequestApprover(this, member)));
    }

    public static FamilyRequest allowance(Member requester, List<Member> keepers, String reason, long amount,
            Instant neededBy, FamilyRequest previous, UUID idempotencyKey, Instant now) {
        if (requester.isKeeper()) {
            throw new DomainException(Kind.FORBIDDEN, "용돈은 구성원만 요청할 수 있어요.");
        }
        // 화면을 열어둔 사이 조금 지난 시각은 받아준다
        if (neededBy != null && (neededBy.isBefore(now.minus(1, ChronoUnit.DAYS)) || neededBy.isAfter(now.plus(366, ChronoUnit.DAYS)))) {
            throw new DomainException(Kind.INVALID, "언제까지 필요한지 다시 골라주세요.");
        }
        FamilyRequest request = new FamilyRequest(
                RequestType.ALLOWANCE, requester, keepers, "용돈 요청", reason, previous, idempotencyKey, now);
        request.allowance = new AllowanceRequest(request, amount, neededBy);
        return request;
    }

    public static FamilyRequest visibility(Member requester, List<Member> keepers, String reason,
            FamilyRequest previous, UUID idempotencyKey, Instant now) {
        if (requester.isKeeper()) {
            throw new DomainException(Kind.FORBIDDEN, "공개 범위는 구성원만 요청할 수 있어요.");
        }
        if (requester.seesAllSpending()) {
            throw new DomainException(Kind.INVALID, "이미 전체 공개로 보고 있어요.");
        }
        return new FamilyRequest(
                RequestType.VISIBILITY, requester, keepers, "모든 지출 보기", reason, previous, idempotencyKey, now);
    }

    public static FamilyRequest agenda(Member requester, List<Member> approvers, String title, String reason,
            FamilyRequest previous, UUID idempotencyKey, Instant now) {
        if (approvers.stream().anyMatch(a -> a.getId().equals(requester.getId()))) {
            throw new DomainException(Kind.INVALID, "나 말고 다른 가족을 골라주세요.");
        }
        // 아직 가입하지 않은 사람은 승인할 수 없어 의제가 끝나지 않는다
        if (approvers.stream().anyMatch(a -> !a.hasJoined())) {
            throw new DomainException(Kind.INVALID, "아직 가입하지 않은 가족은 결정할 사람으로 고를 수 없어요.");
        }
        return new FamilyRequest(RequestType.AGENDA, requester, approvers, title, reason, previous, idempotencyKey, now);
    }

    /** 반려는 한 명이면 끝난다. 승인은 종류별 조건을 채웠을 때 끝나고, 아직이면 대기로 남는다. */
    public void decide(Member member, Decision decision, String comment, Instant now) {
        status.requirePending();
        RequestApprover approver = approvers.stream().filter(a -> a.isFor(member)).findFirst()
                .orElseThrow(() -> new DomainException(Kind.FORBIDDEN, "이 요청을 결정할 사람이 아니에요."));
        if (decision == Decision.REJECTED && (comment == null || comment.isBlank())) {
            throw new DomainException(Kind.INVALID, "거절할 때는 이유를 적어주세요.");
        }
        approver.decide(decision, comment, now);

        if (decision == Decision.REJECTED) {
            status = status.changeTo(RequestStatus.REJECTED);
        } else if (type.isApprovedBy(approvers)) {
            status = status.changeTo(RequestStatus.APPROVED);
        }
    }

    private void requireRetryableBy(Member member, RequestType type) {
        if (!requester.getId().equals(member.getId()) || this.type != type || status != RequestStatus.REJECTED) {
            throw new DomainException(Kind.INVALID, "거절된 내 요청만 다시 올릴 수 있어요.");
        }
    }

    /** 살림지기는 가족의 모든 요청을, 구성원은 자기가 올렸거나 결정할 요청만 본다. */
    public boolean isVisibleTo(Member member) {
        return familyId.equals(member.getFamilyId())
                && (member.isKeeper() || requester.getId().equals(member.getId())
                        || approvers.stream().anyMatch(a -> a.isFor(member)));
    }

    boolean hasNewResultFor(Member member) {
        return status != RequestStatus.PENDING && resultSeenAt == null && requester.getId().equals(member.getId());
    }

    public boolean isApproved() {
        return status == RequestStatus.APPROVED;
    }

    public Long getId() {
        return id;
    }

    public Member getRequester() {
        return requester;
    }

    public RequestType getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getReason() {
        return reason;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public Long getPreviousRequestId() {
        return previousRequestId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<RequestApprover> getApprovers() {
        return approvers;
    }

    /** 용돈 요청이 아니면 null이다. */
    public AllowanceRequest getAllowance() {
        return allowance;
    }
}
