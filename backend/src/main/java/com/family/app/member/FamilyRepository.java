package com.family.app.member;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface FamilyRepository extends JpaRepository<Family, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Family f where f.id = :id")
    Family findByIdForUpdate(Long id);

    /** 읽는 동안 구성원이 나가지 못하게 한다. 함께 읽는 것은 서로 막지 않는다. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select f from Family f where f.id = :id")
    Family findByIdForShare(Long id);
}
