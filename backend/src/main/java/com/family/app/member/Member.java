package com.family.app.member;

import java.time.Instant;
import java.time.LocalDate;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;

import org.hibernate.annotations.DynamicUpdate;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** 바꾼 칸만 저장한다. 공개 범위를 바꾸는 동안 다른 요청이 올린 loginVersion을 옛 값으로 덮지 않는다. */
@Entity
@DynamicUpdate
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long familyId;
    @Enumerated(EnumType.STRING)
    private Role role;
    private String name;
    private LocalDate birthDate;
    /** 살림지기는 null이다. */
    @Enumerated(EnumType.STRING)
    private Visibility visibility;
    /** 마지막으로 초대 링크로 들어온 때(가족을 만든 살림지기는 만든 때). 아직 들어온 적이 없으면 null이다. */
    private Instant joinedAt;
    private int loginVersion;
    /** 우리 집에서 나간 때. 나간 사람의 이름과 생년월일은 비어 있다. */
    private Instant leftAt;

    protected Member() {
    }

    public Member(Long id, Long familyId, Role role, String name, LocalDate birthDate, Visibility visibility) {
        this.id = id;
        this.familyId = familyId;
        this.role = role;
        this.name = name;
        this.birthDate = birthDate;
        this.visibility = visibility;
    }

    public static Member keeper(Long familyId, String name) {
        return new Member(null, familyId, Role.KEEPER, name, null, null);
    }

    public static Member member(Long familyId, String name, LocalDate birthDate, Visibility visibility) {
        return new Member(null, familyId, Role.MEMBER, name, birthDate, visibility);
    }

    public void rename(String name) {
        this.name = name;
    }

    public void join(Instant now) {
        this.joinedAt = now;
    }

    /** 지금 앱을 쓰는 가족인지. 나간 사람은 결정할 사람이나 받는 사람이 될 수 없다. */
    public boolean hasJoined() {
        return joinedAt != null && leftAt == null;
    }

    /** 결정 이력에 남을 이름까지 지운다. */
    void leave(Instant now) {
        this.name = "나간 가족";
        this.birthDate = null;
        this.leftAt = now;
    }

    public boolean hasLeft() {
        return leftAt != null;
    }

    boolean hasLeftAfter(Instant time) {
        return hasLeft() && leftAt.isAfter(time);
    }

    public boolean isSameFamily(Member other) {
        return familyId.equals(other.familyId);
    }

    public void requireKeeper(String message) {
        if (!isKeeper()) {
            throw new DomainException(Kind.FORBIDDEN, message);
        }
    }

    public boolean isKeeper() {
        return role == Role.KEEPER;
    }

    public boolean seesAllSpending() {
        return isKeeper() || visibility == Visibility.FULL;
    }

    public void changeVisibility(Visibility visibility) {
        if (isKeeper()) {
            throw new IllegalStateException("살림지기에게는 공개 범위가 없다");
        }
        this.visibility = visibility;
    }

    public Long getId() {
        return id;
    }

    public Long getFamilyId() {
        return familyId;
    }

    public Role getRole() {
        return role;
    }

    public String getName() {
        return name;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }

    public int getLoginVersion() {
        return loginVersion;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public Visibility getVisibility() {
        return visibility;
    }
}
