package com.family.app.photo;

import java.time.Instant;
import java.util.UUID;

import com.family.app.member.Member;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** 사진의 기록. 그림은 PhotoStore에 있다. */
@Entity
public class Photo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long familyId;
    @ManyToOne(fetch = FetchType.LAZY)
    private Member uploader;
    private String caption;
    private int width;
    private int height;
    @JdbcTypeCode(SqlTypes.CHAR)
    private String idempotencyKey;
    private Instant uploadedAt;

    protected Photo() {
    }

    Photo(Member uploader, String caption, PhotoImage full, UUID idempotencyKey, Instant now) {
        this.familyId = uploader.getFamilyId();
        this.uploader = uploader;
        this.caption = caption;
        this.width = full.width();
        this.height = full.height();
        this.idempotencyKey = idempotencyKey.toString();
        this.uploadedAt = now;
    }

    /** 편지와 달리 우리 가족이면 모두 본다. */
    boolean isVisibleTo(Member member) {
        return familyId.equals(member.getFamilyId());
    }

    /** 살림지기도 지울 수 있다. 아이가 올린 위험한 사진을 바로 내릴 수 있어야 한다. */
    boolean isDeletableBy(Member member) {
        return isVisibleTo(member) && (member.isKeeper() || uploader.getId().equals(member.getId()));
    }

    public Long getId() {
        return id;
    }

    public Long getFamilyId() {
        return familyId;
    }

    public Member getUploader() {
        return uploader;
    }

    /** 안 적었으면 빈 글이다. */
    public String getCaption() {
        return caption;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }
}
