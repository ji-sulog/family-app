package com.family.app.bulletin;

import java.util.List;

import com.family.app.bulletin.BulletinService.BulletinPage;
import com.family.app.member.CurrentMember;
import com.family.app.member.Member;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/bulletins")
class BulletinController {

    private final BulletinService service;
    private final BulletinWriter writer;

    BulletinController(BulletinService service, BulletinWriter writer) {
        this.service = service;
        this.writer = writer;
    }

    @PostMapping
    BulletinView post(@CurrentMember Member me, @Valid @RequestBody BulletinPost body) {
        return service.submit(me, body);
    }

    @GetMapping("/now")
    List<BulletinView> now(@CurrentMember Member me) {
        return service.now(me);
    }

    /** before가 없으면 가장 최근 것부터 준다. */
    @GetMapping
    BulletinPage list(@CurrentMember Member me, @RequestParam(defaultValue = "" + Long.MAX_VALUE) long before) {
        return service.list(me, before);
    }

    @PostMapping("/{id}/check")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void check(@CurrentMember Member me, @PathVariable Long id) {
        writer.check(me, id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@CurrentMember Member me, @PathVariable Long id) {
        writer.remove(me, id);
    }
}
