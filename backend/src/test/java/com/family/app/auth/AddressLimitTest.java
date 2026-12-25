package com.family.app.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import com.family.app.common.DomainException;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class AddressLimitTest {

    private Instant now = Instant.parse("2026-12-25T00:00:00Z");
    private final AddressLimit limit = new AddressLimit(3, new Clock() {
        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }
    });

    @Test
    void 한_주소에서_너무_여러_번_시도하면_막고_다른_주소와_시간이_지난_뒤에는_받는다() {
        for (int i = 0; i < 3; i++) {
            assertThat(send("POST", "203.0.113.1")).isTrue();
        }
        assertThatThrownBy(() -> send("POST", "203.0.113.1")).isInstanceOf(DomainException.class);
        assertThat(send("POST", "203.0.113.2")).isTrue();
        // 웹의 사전 확인(OPTIONS)은 세지 않는다
        assertThat(send("OPTIONS", "203.0.113.1")).isTrue();

        now = now.plus(Duration.ofMinutes(10));
        assertThat(send("POST", "203.0.113.1")).isTrue();
    }

    private boolean send(String method, String address) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/auth/login");
        request.setRemoteAddr(address);
        return limit.preHandle(request, null, null);
    }
}
