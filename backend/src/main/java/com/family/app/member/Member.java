package com.family.app.member;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long familyId;
    @Enumerated(EnumType.STRING)
    private Role role;
    private String name;
    private LocalDate birthDate;
    /** 부모는 null이다. */
    @Enumerated(EnumType.STRING)
    private Visibility visibility;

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

    public boolean isParent() {
        return role == Role.PARENT;
    }

    public boolean seesAllSpending() {
        return isParent() || visibility == Visibility.FULL;
    }

    public void changeVisibility(Visibility visibility) {
        if (isParent()) {
            throw new IllegalStateException("부모에게는 공개 범위가 없다");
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

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public Visibility getVisibility() {
        return visibility;
    }
}
