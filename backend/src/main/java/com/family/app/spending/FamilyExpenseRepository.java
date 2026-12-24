package com.family.app.spending;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface FamilyExpenseRepository extends JpaRepository<FamilyExpense, Long> {

    List<FamilyExpense> findByFamilyIdAndExpenseMonthAndCategoryIn(
            Long familyId, String expenseMonth, Collection<ExpenseCategory> categories);

    /** 부모 둘이 같은 달을 동시에 처음 적어도 유니크 제약 오류 없이 나중 값으로 남는다. */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO family_expense (family_id, expense_month, category, amount)
            VALUES (:familyId, :month, :category, :amount)
            ON CONFLICT (family_id, expense_month, category) DO UPDATE SET amount = excluded.amount
            """)
    void upsert(Long familyId, String month, String category, long amount);
}
