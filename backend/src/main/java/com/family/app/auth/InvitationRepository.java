package com.family.app.auth;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface InvitationRepository extends JpaRepository<Invitation, Long> {

    Optional<Invitation> findByCodeHash(String codeHash);

    @Query("select i.memberId from Invitation i where i.codeHash = :codeHash")
    Optional<Long> findMemberId(String codeHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invitation i where i.codeHash = :codeHash")
    Optional<Invitation> findByCodeHashForUpdate(String codeHash);

    /** 다시 만들면 이전 링크는 못 쓰게 된다. */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO invitation (member_id, code_hash, expires_at, issued_by) VALUES (:memberId, :codeHash, :expiresAt, :issuedBy)
            ON CONFLICT (member_id) DO UPDATE
            SET code_hash = excluded.code_hash, expires_at = excluded.expires_at, issued_by = excluded.issued_by
            """)
    void issue(Long memberId, String codeHash, Instant expiresAt, Long issuedBy);

    @Modifying
    @Query(nativeQuery = true, value = "DELETE FROM invitation WHERE issued_by = :memberId")
    void deleteIssuedBy(Long memberId);
}
