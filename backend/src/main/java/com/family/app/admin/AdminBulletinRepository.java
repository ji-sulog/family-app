package com.family.app.admin;

import java.util.List;

import com.family.app.bulletin.Bulletin;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

/** 읽기만 한다. */
interface AdminBulletinRepository extends Repository<Bulletin, Long> {

    @EntityGraph(attributePaths = "author")
    List<Bulletin> findByFamilyIdOrderByIdDesc(Long familyId, Limit limit);
}
