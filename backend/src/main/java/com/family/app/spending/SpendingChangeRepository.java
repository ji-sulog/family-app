package com.family.app.spending;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface SpendingChangeRepository extends JpaRepository<SpendingChange, Long> {

    /** 칸마다 마지막으로 고친 기록 하나씩. */
    @Query("""
            select new com.family.app.spending.SpendingView$LastChange(
                c.category, c.memberId, m.name, c.beforeAmount, c.changedAt)
            from SpendingChange c join Member m on m.id = c.changedBy
            where c.id in (
                select max(x.id) from SpendingChange x
                where x.familyId = :familyId and x.expenseMonth = :month
                group by x.category, x.memberId)
            """)
    List<SpendingView.LastChange> findLast(Long familyId, String month);
}
