package com.family.app.photo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface PhotoRepository extends JpaRepository<Photo, Long> {

    Optional<Photo> findByIdempotencyKey(String idempotencyKey);

    @EntityGraph(attributePaths = "uploader")
    List<Photo> findByFamilyIdAndIdLessThanOrderByIdDesc(Long familyId, Long before, Limit limit);

    @EntityGraph(attributePaths = "uploader")
    Optional<Photo> findWithUploaderById(Long id);

    long countByFamilyId(Long familyId);

    /** 둘이 동시에 지워도 괜찮다. 그림은 DB가 함께 지운다. */
    @Modifying
    @Query("delete from Photo p where p.id = :id")
    void remove(Long id);
}
