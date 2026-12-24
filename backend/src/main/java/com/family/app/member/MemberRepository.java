package com.family.app.member;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    List<Member> findByFamilyIdOrderById(Long familyId);

    List<Member> findByFamilyIdAndRoleOrderById(Long familyId, Role role);

    boolean existsByIdAndLoginVersion(Long id, int loginVersion);

    /** 이 사람의 지금까지 로그인을 모든 기기에서 끊는다. */
    @Transactional
    @Modifying
    @Query("update Member m set m.loginVersion = m.loginVersion + 1 where m.id = :id")
    void endLogins(Long id);
}
