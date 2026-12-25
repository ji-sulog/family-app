package com.family.app.request;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface FamilyRequestRepository extends JpaRepository<FamilyRequest, Long> {

    /** SELECT ... FOR UPDATE. 먼저 온 결정이 커밋될 때까지 다음 결정은 여기서 기다린다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from FamilyRequest r where r.id = :id")
    Optional<FamilyRequest> findByIdForUpdate(Long id);

    Optional<FamilyRequest> findByIdempotencyKey(String idempotencyKey);

    boolean existsByRequesterIdAndTypeAndStatus(Long requesterId, RequestType type, RequestStatus status);

    @Modifying
    @Query("""
            update FamilyRequest r set r.resultSeenAt = :now
            where r.id = :id and r.requester.id = :memberId and r.resultSeenAt is null
              and r.status <> com.family.app.request.RequestStatus.PENDING
            """)
    void markResultSeen(Long id, Long memberId, Instant now);

    @EntityGraph(attributePaths = {"requester", "allowance"})
    @Query("""
            select r from FamilyRequest r
            where r.familyId = :familyId
              and (:seesAll = true or r.requester.id = :memberId
                   or exists (select 1 from RequestApprover a where a.request = r and a.member.id = :memberId))
            order by r.id desc
            """)
    List<FamilyRequest> findVisible(Long familyId, Long memberId, boolean seesAll, Limit limit);
}
