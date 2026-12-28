package com.family.app.memo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface MemoRepository extends JpaRepository<Memo, Long> {

    Optional<Memo> findByIdempotencyKey(String idempotencyKey);

    List<Memo> findByMemberIdAndIdLessThanOrderByIdDesc(Long memberId, Long before, Limit limit);

    /** 보고 있던 글 그대로일 때만 고친다. 두 기기에서 동시에 고쳐도 하나만 1을 돌려받는다. */
    @Transactional
    @Modifying
    @Query("""
            update Memo d set d.body = :body, d.version = d.version + 1
            where d.id = :id and d.memberId = :memberId and d.version = :version
            """)
    int edit(Long id, Long memberId, int version, String body);

    @Transactional
    @Modifying
    @Query("delete from Memo d where d.id = :id and d.memberId = :memberId")
    void remove(Long id, Long memberId);
}
