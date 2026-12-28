package com.family.app.letter;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** 읽을 수 있는 사람인지는 확인하지 않는다. 가족용 조회는 LetterReader를 거친다. */
public interface LetterRepository extends JpaRepository<Letter, Long> {

    Optional<Letter> findByIdempotencyKey(String idempotencyKey);

    List<Letter> findBySenderIdAndIdLessThanOrderByIdDesc(Long senderId, Long before, Limit limit);

    /** 도착한 순서로 준다. 예약한 편지는 먼저 쓴 것이 나중에 도착할 수 있어서 번호로는 줄을 세울 수 없다. */
    @Query("""
            select l from LetterRecipient r join r.letter l
            where r.id.memberId = :memberId and (l.arrivesAt < :until or l.arrivesAt = :until and l.id < :before)
            order by l.arrivesAt desc, l.id desc
            """)
    List<Letter> findReceived(Long memberId, Instant until, Long before, Limit limit);

    @Query("""
            select r.letter.arrivesAt from LetterRecipient r
            where r.id.letterId = :id and r.id.memberId = :memberId and r.letter.arrivesAt <= :now
            """)
    Optional<Instant> findArrival(Long id, Long memberId, Instant now);

    /** 도착했는데 안 읽은 편지를 보낸 사람의 이름. 편지 한 통에 한 줄이고 최근 것부터다. */
    @Query("""
            select r.letter.sender.name from LetterRecipient r
            where r.id.memberId = :memberId and r.readAt is null and r.letter.arrivesAt <= :now
            order by r.letter.arrivesAt desc, r.id.letterId desc
            """)
    List<String> findUnreadSenders(Long memberId, Instant now);

    /** 도착했고 아직 안 읽었을 때만 채운다. 두 기기에서 동시에 열어도 처음 시각이 남는다. */
    @Modifying
    @Query("""
            update LetterRecipient r set r.readAt = :now
            where r.id.letterId = :id and r.id.memberId = :memberId and r.readAt is null
              and exists (select 1 from Letter l where l.id = :id and l.arrivesAt <= :now)
            """)
    void markRead(Long id, Long memberId, Instant now);
}
