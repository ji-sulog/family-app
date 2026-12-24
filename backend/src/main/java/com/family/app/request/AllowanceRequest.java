package com.family.app.request;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;

/** 용돈 요청에만 있는 정보. 결재로 치면 공통 문서에 붙는 양식별 데이터다. */
@Entity
public class AllowanceRequest {

    @Id
    private Long requestId;
    @MapsId
    @OneToOne(fetch = FetchType.LAZY)
    private FamilyRequest request;
    private long amount;
    private Instant neededBy;

    protected AllowanceRequest() {
    }

    AllowanceRequest(FamilyRequest request, long amount, Instant neededBy) {
        this.request = request;
        this.amount = amount;
        this.neededBy = neededBy;
    }

    public long getAmount() {
        return amount;
    }

    public Instant getNeededBy() {
        return neededBy;
    }
}
