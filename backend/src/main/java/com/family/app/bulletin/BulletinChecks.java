package com.family.app.bulletin;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 누가 확인했는지 */
@Component
class BulletinChecks {

    private final JdbcClient jdbc;

    BulletinChecks(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 두 기기에서 동시에 눌러도 한 줄이고 처음 시각이 남는다.
     * 공지를 잠그고 더해서, 그사이 내려간 공지면 오류 없이 아무것도 더하지 않는다.
     */
    void add(Long bulletinId, Long memberId, Instant now) {
        jdbc.sql("""
                INSERT INTO bulletin_check (bulletin_id, member_id, checked_at)
                SELECT id, :member, :now FROM bulletin WHERE id = :id FOR KEY SHARE
                ON CONFLICT DO NOTHING
                """).param("member", memberId).param("now", Timestamp.from(now)).param("id", bulletinId).update();
    }

    /** 공지마다 확인한 사람들. 아무도 확인하지 않은 공지는 들어 있지 않다. */
    Map<Long, Set<Long>> find(Collection<Long> bulletinIds) {
        Map<Long, Set<Long>> found = new HashMap<>();
        if (!bulletinIds.isEmpty()) {
            jdbc.sql("SELECT bulletin_id, member_id FROM bulletin_check WHERE bulletin_id IN (:ids)").param("ids", bulletinIds)
                    .query(row -> {
                        found.computeIfAbsent(row.getLong(1), id -> new HashSet<>()).add(row.getLong(2));
                    });
        }
        return found;
    }
}
