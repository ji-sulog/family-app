package com.family.app.allowance;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AllowanceEntryRepository extends JpaRepository<AllowanceEntry, Long> {

    /** 한 달 용돈. regular는 정기 용돈, requested는 승인된 요청의 합이다. */
    record MonthlyAllowance(Long childId, Long regular, Long requested) {
    }

    @Query("""
            select new com.family.app.allowance.AllowanceEntryRepository$MonthlyAllowance(
                e.childId,
                sum(case when e.requestId is null then e.amount else 0L end),
                sum(case when e.requestId is null then 0L else e.amount end))
            from AllowanceEntry e
            where e.childId in :childIds and e.expenseMonth = :month
            group by e.childId
            """)
    List<MonthlyAllowance> sumByChild(Collection<Long> childIds, String month);

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO allowance_entry (child_id, expense_month, amount) VALUES (:childId, :month, :amount)
            ON CONFLICT (child_id, expense_month) WHERE request_id IS NULL DO UPDATE SET amount = excluded.amount
            """)
    void upsertRegular(Long childId, String month, long amount);
}
