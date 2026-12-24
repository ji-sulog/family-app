package com.family.app.member;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MemberController {

    record MemberView(Long id, String name, Role role) {
    }

    private final MemberRepository members;

    MemberController(MemberRepository members) {
        this.members = members;
    }

    @GetMapping("/api/members")
    List<MemberView> family(@CurrentMember Member me) {
        return members.findByFamilyIdOrderById(me.getFamilyId()).stream()
                .map(m -> new MemberView(m.getId(), m.getName(), m.getRole()))
                .toList();
    }
}
