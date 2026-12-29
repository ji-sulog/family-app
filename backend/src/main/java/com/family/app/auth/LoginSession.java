package com.family.app.auth;

import java.util.List;

import com.family.app.member.LoginMember;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class LoginSession {

    private final SecurityContextRepository contexts;
    private final PinLock pinLock;

    LoginSession(SecurityContextRepository contexts, PinLock pinLock) {
        this.contexts = contexts;
        this.pinLock = pinLock;
    }

    public void start(LoginMember login, HttpServletRequest request, HttpServletResponse response) {
        begin(login, request, response);
        pinLock.open(request.getSession());
    }

    /** 로그인 전의 세션은 버리고 새로 시작한다(세션 고정 공격 방지). */
    public void begin(Object login, HttpServletRequest request, HttpServletResponse response) {
        end(request);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(login, null, List.of()));
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
    }

    public void end(HttpServletRequest request) {
        if (request.getSession(false) != null) {
            request.getSession(false).invalidate();
        }
        SecurityContextHolder.clearContext();
    }
}
