package com.family.app.allowance;

import java.time.YearMonth;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** "내 용돈"의 한 줄. */
@Entity
public class AllowanceEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long memberId;
    private Long requestId;
    @JdbcTypeCode(SqlTypes.CHAR)
    private String expenseMonth;
    private long amount;

    protected AllowanceEntry() {
    }

    AllowanceEntry(Long memberId, Long requestId, YearMonth month, long amount) {
        this.memberId = memberId;
        this.requestId = requestId;
        this.expenseMonth = month.toString();
        this.amount = amount;
    }
}
