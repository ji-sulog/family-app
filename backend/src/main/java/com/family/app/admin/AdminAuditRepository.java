package com.family.app.admin;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** 더하고 읽기만 한다. JpaRepository를 쓰면 지우는 메서드까지 딸려 온다. */
interface AdminAuditRepository extends Repository<AdminAudit, Long> {

    /** @param targetName 지운 사람이거나 편지, 사진이면 null */
    record AuditView(Long id, AdminAction action, Long familyId, String familyName, Long targetId, String targetName, Instant at) {
    }

    void save(AdminAudit audit);

    @Query("""
            select new com.family.app.admin.AdminAuditRepository$AuditView(
                a.id, a.action, a.familyId, f.name, a.targetId, m.name, a.at)
            from AdminAudit a left join Family f on f.id = a.familyId left join Member m on m.id = a.targetId and a.action not in (com.family.app.admin.AdminAction.OPEN_LETTER, com.family.app.admin.AdminAction.OPEN_PHOTO)
            order by a.id desc
            """)
    List<AuditView> findLatest(Limit limit);
}
