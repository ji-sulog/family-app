package com.family.app.request;

import java.util.List;

import com.family.app.member.CurrentMember;
import com.family.app.member.Member;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/requests")
class RequestController {

    record DecisionBody(
            @NotNull(message = "승인할지 거절할지 골라주세요.") Decision decision,
            @Size(max = 500, message = "한마디는 500자까지 적을 수 있어요.") String comment) {
    }

    private final RequestService requestService;
    private final DecisionService decisionService;
    private final RequestReader reader;

    RequestController(RequestService requestService, DecisionService decisionService, RequestReader reader) {
        this.requestService = requestService;
        this.decisionService = decisionService;
        this.reader = reader;
    }

    @PostMapping("/allowance")
    RequestView submitAllowance(@CurrentMember Member me, @Valid @RequestBody AllowanceSubmit body) {
        return requestService.submit(me, body);
    }

    @PostMapping("/visibility")
    RequestView submitVisibility(@CurrentMember Member me, @Valid @RequestBody VisibilitySubmit body) {
        return requestService.submit(me, body);
    }

    @PostMapping("/agenda")
    RequestView submitAgenda(@CurrentMember Member me, @Valid @RequestBody AgendaSubmit body) {
        return requestService.submit(me, body);
    }

    @PostMapping("/closure")
    RequestView submitClosure(@CurrentMember Member me, @Valid @RequestBody ClosureSubmit body) {
        return requestService.submit(me, body);
    }

    @PostMapping("/{id}/decision")
    RequestView decide(@CurrentMember Member me, @PathVariable Long id, @Valid @RequestBody DecisionBody body) {
        return decisionService.decide(me, id, body.decision(), body.comment());
    }

    @PostMapping("/{id}/withdraw")
    RequestView withdraw(@CurrentMember Member me, @PathVariable Long id) {
        return decisionService.withdraw(me, id);
    }

    @PostMapping("/{id}/seen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markResultSeen(@CurrentMember Member me, @PathVariable Long id) {
        reader.markResultSeen(me, id);
    }

    @GetMapping
    List<RequestView> list(@CurrentMember Member me) {
        return reader.list(me);
    }

    @GetMapping("/{id}")
    RequestView get(@CurrentMember Member me, @PathVariable Long id) {
        return reader.get(me, id);
    }
}
