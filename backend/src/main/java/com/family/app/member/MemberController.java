package com.family.app.member;

import java.util.List;

import com.family.app.member.MemberService.MeView;
import com.family.app.member.MemberService.MemberView;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

@RestController
class MemberController {

    record VisibilityBody(@NotNull(message = "공개 범위를 골라주세요.") Visibility visibility) {
    }

    private final MemberService service;

    MemberController(MemberService service) {
        this.service = service;
    }

    @GetMapping("/api/me")
    MeView me(@CurrentMember Member me) {
        return service.me(me);
    }

    @GetMapping("/api/members")
    List<MemberView> family(@CurrentMember Member me) {
        return service.family(me);
    }

    @PostMapping("/api/members")
    List<MemberView> register(@CurrentMember Member me, @Valid @RequestBody MemberRegister body) {
        service.register(me, body);
        return service.family(me);
    }

    @DeleteMapping("/api/members/{id}")
    List<MemberView> remove(@CurrentMember Member me, @PathVariable Long id) {
        service.remove(me, id);
        return service.family(me);
    }

    @PutMapping("/api/members/{id}/visibility")
    List<MemberView> changeVisibility(@CurrentMember Member me, @PathVariable Long id,
            @Valid @RequestBody VisibilityBody body) {
        service.changeVisibility(me, id, body.visibility());
        return service.family(me);
    }
}
