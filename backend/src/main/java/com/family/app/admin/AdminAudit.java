package com.family.app.admin;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** 관리자가 열어본 것과 바꾼 것 한 줄. 링크 값이나 고친 이름은 적지 않는다. */
@Entity
class AdminAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Enumerated(EnumType.STRING)
    private AdminAction action;
    private Long familyId;
    /** 구성원의 번호. 편지를 연 것이면 편지의 번호이고, 가족을 열어본 것이면 null이다. */
    private Long targetId;
    private Instant at;

    protected AdminAudit() {
    }

    AdminAudit(AdminAction action, Long familyId, Long targetId, Instant at) {
        this.action = action;
        this.familyId = familyId;
        this.targetId = targetId;
        this.at = at;
    }
}
