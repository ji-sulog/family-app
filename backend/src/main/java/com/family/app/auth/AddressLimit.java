package com.family.app.auth;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 로그인하지 않고 부를 수 있는 요청을 접속한 주소마다 센다. 아이디별 잠금은 여러 아이디를 번갈아 시도하는 것을 막지 못한다.
 * shortcut: 이 서버의 메모리에만 센다. 서버를 여러 대로 늘리면 함께 쓰는 곳에 세야 한다.
 */
@Component
class AddressLimit implements HandlerInterceptor, WebMvcConfigurer {

    private static final Duration WINDOW = Duration.ofMinutes(10);
    /** 이보다 많은 주소를 기억하게 되면 지난 것을 지운다. */
    private static final int CLEAN_UP_AT = 10_000;

    private record Tries(long since, int count) {
    }

    private final Map<String, Tries> tries = new ConcurrentHashMap<>();
    private final int limit;
    private final Clock clock;

    AddressLimit(@Value("${app.guest-tries-per-address}") int limit, Clock clock) {
        this.limit = limit;
        this.clock = clock;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/auth/login", "/api/auth/families", "/api/auth/join",
                "/api/auth/invitation", "/api/admin/login", "/api/demo/families");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            return true;
        }
        long now = clock.millis();
        if (tries.size() > CLEAN_UP_AT) {
            tries.values().removeIf(t -> isOver(t, now));
        }
        Tries mine = tries.compute(request.getRemoteAddr(),
                (address, t) -> t == null || isOver(t, now) ? new Tries(now, 1) : new Tries(t.since(), t.count() + 1));
        if (mine.count() > limit) {
            throw new DomainException(Kind.TOO_MANY, "너무 여러 번 시도했어요. 10분 뒤에 다시 해주세요.");
        }
        return true;
    }

    private static boolean isOver(Tries t, long now) {
        return now - t.since() >= WINDOW.toMillis();
    }
}
