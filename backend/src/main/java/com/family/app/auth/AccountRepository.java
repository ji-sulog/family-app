package com.family.app.auth;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByLoginId(String loginId);

    /** 동시에 틀려도 빠짐없이 세도록 읽고 더하지 않고 DB에서 바로 더한다. 다섯 번째면 잠그고 다시 센다. */
    @Transactional
    @Modifying
    @Query("""
            update Account a set
              a.lockedUntil = case when a.failedCount >= 4 then :lockUntil else a.lockedUntil end,
              a.failedCount = case when a.failedCount >= 4 then 0 else a.failedCount + 1 end
            where a.memberId = :memberId
            """)
    void recordFailure(Long memberId, Instant lockUntil);

    @Transactional
    @Modifying
    @Query("update Account a set a.failedCount = 0, a.lockedUntil = null where a.memberId = :memberId")
    void clearFailures(Long memberId);
}
