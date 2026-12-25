package com.family.app.member;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.LockModeType;

public interface MemberRepository extends JpaRepository<Member, Long> {

    List<Member> findByFamilyIdOrderById(Long familyId);

    List<Member> findByFamilyIdInOrderById(Collection<Long> familyIds);

    List<Member> findByFamilyIdAndRoleOrderById(Long familyId, Role role);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.id = :id")
    Optional<Member> findByIdForUpdate(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.id in :ids order by m.id")
    List<Member> findAllByIdForUpdate(Collection<Long> ids);

    boolean existsByFamilyIdAndName(Long familyId, String name);

    boolean existsByFamilyIdAndNameAndIdNot(Long familyId, String name, Long id);

    /** 아이디와 비밀번호가 있는지. 없으면 로그아웃한 뒤 혼자서는 다시 들어올 수 없다. */
    @Query(nativeQuery = true, value = "SELECT EXISTS (SELECT 1 FROM account WHERE member_id = :id)")
    boolean hasPassword(Long id);

    boolean existsByIdAndLoginVersion(Long id, int loginVersion);

    /** 이 사람의 지금까지 로그인을 모든 기기에서 끊는다. */
    @Transactional
    @Modifying
    @Query("update Member m set m.loginVersion = m.loginVersion + 1 where m.id = :id")
    void endLogins(Long id);
}
