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

    protected Member() {
    }

    public Member(Long id, Long familyId, Role role, String name, LocalDate birthDate) {
        this.id = id;
        this.familyId = familyId;
        this.role = role;
        this.name = name;
        this.birthDate = birthDate;
    }

    public boolean isParent() {
        return role == Role.PARENT;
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
}
