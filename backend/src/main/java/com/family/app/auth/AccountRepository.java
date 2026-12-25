package com.family.app.auth;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByLoginId(String loginId);

    /** 비교하기 전에 기회를 먼저 하나 쓴다. 다섯 번째면 미리 잠그고, 맞으면 clearFailures가 푼다. 잠겨 있으면 0을 돌려준다. */
    @Transactional
    @Modifying
    @Query("""
            update Account a set
              a.lockedUntil = case when a.failedCount >= 4 then :lockUntil else a.lockedUntil end,
              a.failedCount = case when a.failedCount >= 4 then 0 else a.failedCount + 1 end
            where a.memberId = :memberId and (a.lockedUntil is null or a.lockedUntil <= :now)
            """)
    int useTry(Long memberId, Instant now, Instant lockUntil);

    @Transactional
    @Modifying
    @Query("update Account a set a.passwordHash = :hash, a.failedCount = 0, a.lockedUntil = null where a.memberId = :memberId")
    void changePassword(Long memberId, String hash);

    @Transactional
    @Modifying
    @Query("update Account a set a.failedCount = 0, a.lockedUntil = null where a.memberId = :memberId")
    void clearFailures(Long memberId);
}
