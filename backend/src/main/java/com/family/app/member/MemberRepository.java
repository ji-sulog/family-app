package com.family.app.member;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {

    List<Member> findByFamilyIdOrderById(Long familyId);

    List<Member> findByFamilyIdAndRoleOrderById(Long familyId, Role role);
}
