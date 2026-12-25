package com.family.app.auth;

import java.time.Clock;
import java.time.Duration;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.LoginMember;
import com.family.app.member.MemberRepository;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * 5분 넘게 요청이 없었으면 숫자 4자리를 넣을 때까지 아무것도 내주지 않는다.
 * 앱은 켜져 있는 동안 15초마다 요청하므로, 요청이 끊긴 시간이 곧 앱을 떠나 있던 시간이다.
 */
@Component
class PinLock implements HandlerInterceptor, WebMvcConfigurer {

    static final String LAST_SEEN = "pin.lastSeen";
    /** 이 기기에서 번호를 틀린 횟수 */
    private static final String FAILURES = "pin.failures";
    static final Duration LOCK_AFTER = Duration.ofMinutes(5);
    private static final Duration SAVE_EVERY = Duration.ofSeconds(30);

    private final MemberRepository members;
    private final Clock clock;

    PinLock(MemberRepository members, Clock clock) {
        this.members = members;
        this.clock = clock;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 잠겨 있어도 번호를 넣거나 로그아웃할 수는 있어야 한다
        registry.addInterceptor(this).addPathPatterns("/api/**").excludePathPatterns("/api/auth/**", "/api/local/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof LoginMember me) || !me.hasPin()) {
            return true;
        }
        HttpSession session = request.getSession();
        long now = clock.millis();
        // 기록이 없으면 잠긴 것으로 본다
        long away = session.getAttribute(LAST_SEEN) instanceof Long lastSeen ? now - lastSeen : Long.MAX_VALUE;
        if (away > LOCK_AFTER.toMillis()) {
            // 이미 끊긴 로그인에 번호를 물으면 맞는 번호를 넣어도 들어갈 수 없다
            if (!members.existsByIdAndLoginVersion(me.id(), me.loginVersion())) {
                throw new DomainException(Kind.UNAUTHENTICATED, "다시 로그인해주세요.");
            }
            throw new DomainException(Kind.LOCKED, "숫자 4자리를 넣어주세요.");
        }
        if (away > SAVE_EVERY.toMillis()) {
            session.setAttribute(LAST_SEEN, now);
        }
        return true;
    }

    int failures(HttpSession session) {
        return session.getAttribute(FAILURES) instanceof Integer failures ? failures : 0;
    }

    void addFailure(HttpSession session) {
        session.setAttribute(FAILURES, failures(session) + 1);
    }

    void open(HttpSession session) {
        // 지우지 않고 0으로 둔다. 세션 표에 줄이 없으면 동시에 틀렸을 때 서로 새로 넣다가 충돌한다
        session.setAttribute(FAILURES, 0);
        session.setAttribute(LAST_SEEN, clock.millis());
    }
}
