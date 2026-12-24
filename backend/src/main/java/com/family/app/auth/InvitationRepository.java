package com.family.app.auth;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface InvitationRepository extends JpaRepository<Invitation, Long> {

    /** 같은 코드로 동시에 가입하면 뒤에 온 쪽은 기다렸다가 이미 지워진 코드를 보게 된다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invitation i where i.codeHash = :codeHash")
    Optional<Invitation> findByCodeHashForUpdate(String codeHash);

    /** 다시 만들면 이전 코드는 못 쓰게 된다. */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO invitation (member_id, code_hash, expires_at) VALUES (:memberId, :codeHash, :expiresAt)
            ON CONFLICT (member_id) DO UPDATE SET code_hash = excluded.code_hash, expires_at = excluded.expires_at
            """)
    void issue(Long memberId, String codeHash, Instant expiresAt);
}
