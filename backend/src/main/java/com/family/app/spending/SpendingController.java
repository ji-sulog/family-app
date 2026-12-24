package com.family.app.spending;

import java.time.YearMonth;

import com.family.app.member.CurrentMember;
import com.family.app.member.Member;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/spending/{month}")
class SpendingController {

    private final SpendingService service;

    SpendingController(SpendingService service) {
        this.service = service;
    }

    @GetMapping
    SpendingView view(@CurrentMember Member me, @PathVariable YearMonth month) {
        return service.view(me, month);
    }

    @PutMapping
    SpendingView update(@CurrentMember Member me, @PathVariable YearMonth month,
            @Valid @RequestBody SpendingUpdate body) {
        service.update(me, month, body);
        return service.view(me, month);
    }
}
