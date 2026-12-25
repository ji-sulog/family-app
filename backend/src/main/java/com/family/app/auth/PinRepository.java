package com.family.app.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface PinRepository extends JpaRepository<Pin, Long> {

    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO pin (member_id, pin_hash, failed_count) VALUES (:memberId, :pinHash, 0)
            ON CONFLICT (member_id) DO UPDATE SET pin_hash = excluded.pin_hash, failed_count = 0
            """)
    void set(Long memberId, String pinHash);

    /** 맞는지 보기 전에 기회를 먼저 하나 쓴다. 비교한 뒤에 세면 동시에 여러 번호를 넣어볼 수 있다. */
    @Transactional
    @Modifying
    @Query("update Pin p set p.failedCount = p.failedCount + 1 where p.memberId = :memberId and p.failedCount < "
            + Pin.MAX_TRIES)
    int useTry(Long memberId);

    @Transactional
    @Modifying
    @Query("""
            update Pin p set p.failedCount = case when p.failedCount > :tries then p.failedCount - :tries else 0 end
            where p.memberId = :memberId
            """)
    void giveBack(Long memberId, int tries);
}
