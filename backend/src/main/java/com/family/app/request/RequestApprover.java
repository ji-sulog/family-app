package com.family.app.request;

import java.io.Serializable;
import java.time.Instant;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;

/** 결정할 사람마다 한 줄. 결정하면 이 줄이 채워지고, 그대로 결정 이력이 된다. */
@Entity
public class RequestApprover {

    @Embeddable
    record Id(Long requestId, Long memberId) implements Serializable {
    }

    @EmbeddedId
    private Id id;
    @MapsId("requestId")
    @ManyToOne(fetch = FetchType.LAZY)
    private FamilyRequest request;
    @MapsId("memberId")
    @ManyToOne(fetch = FetchType.LAZY)
    private Member member;
    @Enumerated(EnumType.STRING)
    private Decision decision;
    private String comment;
    private Instant decidedAt;

    protected RequestApprover() {
    }

    RequestApprover(FamilyRequest request, Member member) {
        this.id = new Id(null, member.getId());
        this.request = request;
        this.member = member;
    }

    void decide(Decision decision, String comment, Instant now) {
        if (this.decision != null) {
            throw new DomainException(Kind.CONFLICT, "이미 결정한 요청이에요.");
        }
        this.decision = decision;
        this.comment = comment;
        this.decidedAt = now;
    }

    boolean hasApproved() {
        return decision == Decision.APPROVED;
    }

    boolean isFor(Member other) {
        return member.getId().equals(other.getId());
    }

    public Member getMember() {
        return member;
    }

    public Decision getDecision() {
        return decision;
    }

    public String getComment() {
        return comment;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }
}
