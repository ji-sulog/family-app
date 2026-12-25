package com.family.app.admin;

import java.util.List;

import com.family.app.member.Family;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface AdminFamilyRepository extends Repository<Family, Long> {

    /** 가족 이름이나 구성원 이름에 word가 들어갔거나, 가족 번호나 로그인 아이디가 word와 같은 가족. 빈 값이면 모두 찾는다. */
    @Query("""
            select f from Family f
            where locate(lower(:word), lower(f.name)) > 0
               or exists (select 1 from Member m where m.familyId = f.id and locate(lower(:word), lower(m.name)) > 0)
               or str(f.id) = :word
               or exists (select 1 from Account a join Member m on m.id = a.memberId
                          where m.familyId = f.id and a.loginId = lower(:word))
            order by f.id desc
            """)
    List<Family> search(String word, Limit limit);

    interface Login {

        Long getFamilyId();

        Long getMemberId();

        String getLoginId();
    }

    @Query("""
            select m.familyId as familyId, m.id as memberId, a.loginId as loginId
            from Account a join Member m on m.id = a.memberId
            where m.familyId in :familyIds order by m.id
            """)
    List<Login> findLogins(List<Long> familyIds);
}
