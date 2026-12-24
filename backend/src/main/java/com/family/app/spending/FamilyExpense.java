package com.family.app.spending;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** 달마다 카테고리당 한 줄. 저장은 FamilyExpenseRepository.upsert로 한다. */
@Entity
class FamilyExpense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long familyId;
    @JdbcTypeCode(SqlTypes.CHAR)
    private String expenseMonth;
    @Enumerated(EnumType.STRING)
    private ExpenseCategory category;
    private long amount;

    protected FamilyExpense() {
    }

    ExpenseCategory getCategory() {
        return category;
    }

    long getAmount() {
        return amount;
    }
}
