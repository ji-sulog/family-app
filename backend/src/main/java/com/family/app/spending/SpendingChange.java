package com.family.app.spending;

import java.time.Instant;
import java.time.YearMonth;

import com.family.app.member.Member;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** 살림 칸 하나를 고친 기록. 칸은 category나 memberId(정기 용돈) 중 하나로 정해진다. */
@Entity
class SpendingChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long familyId;
    @JdbcTypeCode(SqlTypes.CHAR)
    private String expenseMonth;
    @Enumerated(EnumType.STRING)
    private ExpenseCategory category;
    private Long memberId;
    private Long changedBy;
    private Long beforeAmount;
    private Instant changedAt;

    protected SpendingChange() {
    }

    SpendingChange(Member by, YearMonth month, ExpenseCategory category, Long memberId, Long beforeAmount, Instant now) {
        this.familyId = by.getFamilyId();
        this.expenseMonth = month.toString();
        this.category = category;
        this.memberId = memberId;
        this.changedBy = by.getId();
        this.beforeAmount = beforeAmount;
        this.changedAt = now;
    }
}
