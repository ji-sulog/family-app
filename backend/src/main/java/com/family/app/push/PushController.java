package com.family.app.push;

import com.family.app.member.CurrentMember;
import com.family.app.member.Member;
import com.family.app.push.PushSubscriptions.Target;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/push")
class PushController {

    private static final String WRONG = "이 브라우저에서는 알림을 켤 수 없어요.";

    record KeyView(String publicKey) {
    }

    /** 브라우저가 만들어준 값. 길이는 표준이 정한 65바이트와 16바이트다. */
    record OnBody(
            @NotNull(message = WRONG) @Size(max = 1000, message = WRONG) String endpoint,
            @NotNull(message = WRONG) @Pattern(regexp = "[A-Za-z0-9_-]{87}", message = WRONG) String publicKey,
            @NotNull(message = WRONG) @Pattern(regexp = "[A-Za-z0-9_-]{22}", message = WRONG) String authSecret) {
    }

    record OffBody(@NotNull(message = WRONG) @Size(max = 1000, message = WRONG) String endpoint) {
    }

    private final PushSubscriptions subscriptions;
    private final PushKeys keys;

    PushController(PushSubscriptions subscriptions, PushKeys keys) {
        this.subscriptions = subscriptions;
        this.keys = keys;
    }

    @GetMapping("/key")
    KeyView key(@CurrentMember Member me) {
        return new KeyView(keys.publicKey());
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void turnOn(@CurrentMember Member me, @Valid @RequestBody OnBody body) {
        subscriptions.turnOn(me, new Target(body.endpoint(), body.publicKey(), body.authSecret()));
    }

    /** 주소에 그 기기로 알림을 보낼 수 있는 값이 들어 있어, 서버 기록에 남지 않게 본문으로 받는다. */
    @PostMapping("/off")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void turnOff(@CurrentMember Member me, @Valid @RequestBody OffBody body) {
        subscriptions.turnOff(me, body.endpoint());
    }
}
