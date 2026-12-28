package com.family.app.memo;

import com.family.app.memo.MemoService.MemoPage;
import com.family.app.memo.MemoService.MemoView;
import com.family.app.member.CurrentMember;
import com.family.app.member.Member;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/memo")
class MemoController {

    private final MemoService service;

    MemoController(MemoService service) {
        this.service = service;
    }

    @PostMapping
    MemoView write(@CurrentMember Member me, @Valid @RequestBody MemoWrite body) {
        return service.submit(me, body);
    }

    /** before가 없으면 가장 최근 것부터 준다. */
    @GetMapping
    MemoPage list(@CurrentMember Member me, @RequestParam(defaultValue = "" + Long.MAX_VALUE) long before) {
        return service.list(me, before);
    }

    @GetMapping("/{id}")
    MemoView get(@CurrentMember Member me, @PathVariable Long id) {
        return service.get(me, id);
    }

    @PutMapping("/{id}")
    MemoView edit(@CurrentMember Member me, @PathVariable Long id, @Valid @RequestBody MemoEdit body) {
        return service.edit(me, id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@CurrentMember Member me, @PathVariable Long id) {
        service.remove(me, id);
    }
}
