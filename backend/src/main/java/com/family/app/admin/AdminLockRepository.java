package com.family.app.admin;

import java.time.Instant;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

interface AdminLockRepository extends Repository<AdminLock, Short> {

    /** AccountRepository.useTry와 같다. 비교하기 전에 기회를 먼저 쓰고, 다섯 번째면 미리 잠근다. 잠겨 있으면 0을 돌려준다. */
    @Transactional
    @Modifying
    @Query("""
            update AdminLock l set
              l.lockedUntil = case when l.failedCount >= 4 then :lockUntil else l.lockedUntil end,
              l.failedCount = case when l.failedCount >= 4 then 0 else l.failedCount + 1 end
            where l.lockedUntil is null or l.lockedUntil <= :now
            """)
    int useTry(Instant now, Instant lockUntil);

    @Transactional
    @Modifying
    @Query("update AdminLock l set l.failedCount = 0, l.lockedUntil = null")
    void clearFailures();
}
