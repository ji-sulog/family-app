package com.family.app.request;

import java.time.Instant;
import java.util.Collection;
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

    boolean existsByPreviousRequestId(Long previousRequestId);

    boolean existsByRequesterIdAndTypeAndStatus(Long requesterId, RequestType type, RequestStatus status);

    boolean existsByFamilyIdAndTypeAndStatus(Long familyId, RequestType type, RequestStatus status);

    /** 이 사람이 결정해야 하는 대기 중인 요청이 있는지 */
    @Query("""
            select count(a) > 0 from RequestApprover a
            where a.member.id = :memberId and a.decision is null
              and a.request.status = com.family.app.request.RequestStatus.PENDING
            """)
    boolean existsWaitingFor(Long memberId);

    @Query("""
            select r.id from FamilyRequest r
            where r.requester.id = :memberId and r.status = com.family.app.request.RequestStatus.PENDING order by r.id
            """)
    List<Long> findPendingIds(Long memberId);

    @Modifying
    @Query("""
            update FamilyRequest r set r.resultSeenAt = :now
            where r.id = :id and r.requester.id = :memberId and r.resultSeenAt is null
              and r.status <> com.family.app.request.RequestStatus.PENDING
            """)
    void markResultSeen(Long id, Long memberId, Instant now);

    /** 건수가 넘치면 오래된 것부터 빠지되, 올린 사람이 아직 안 열어본 결과는 끝까지 남긴다. */
    @EntityGraph(attributePaths = {"requester", "allowance"})
    @Query("""
            select r from FamilyRequest r
            where r.familyId = :familyId and r.status in :statuses
              and (:seesAll = true or r.openToFamily = true or r.requester.id = :memberId
                   or exists (select 1 from RequestApprover a where a.request = r and a.member.id = :memberId))
            order by case when r.requester.id = :memberId and r.resultSeenAt is null then 0 else 1 end, r.id desc
            """)
    List<FamilyRequest> findVisible(Long familyId, Long memberId, boolean seesAll, Collection<RequestStatus> statuses, Limit limit);
}
