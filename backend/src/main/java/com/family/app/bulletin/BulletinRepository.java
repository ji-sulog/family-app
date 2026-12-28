package com.family.app.bulletin;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface BulletinRepository extends JpaRepository<Bulletin, Long> {

    @EntityGraph(attributePaths = "author")
    Optional<Bulletin> findByIdempotencyKey(String idempotencyKey);

    @EntityGraph(attributePaths = "author")
    List<Bulletin> findByFamilyIdAndShowUntilGreaterThanEqualOrderByIdDesc(Long familyId, LocalDate today);

    @EntityGraph(attributePaths = "author")
    List<Bulletin> findByFamilyIdAndIdLessThanOrderByIdDesc(Long familyId, Long before, Limit limit);

    long countByFamilyIdAndShowUntilGreaterThanEqual(Long familyId, LocalDate today);

    /** 둘이 동시에 내려도 괜찮다. 확인한 기록은 DB가 함께 지운다. */
    @Modifying
    @Query("delete from Bulletin b where b.id = :id")
    void remove(Long id);
}
