package com.family.app.member;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;

import org.springframework.context.annotation.Profile;
import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * 로그인이 없는 동안 X-Member-Id 헤더를 그대로 믿는다. 누구든 부모인 척할 수 있으므로 local 프로필에서만 만든다.
 * 다른 프로필에서는 WebConfig가 이 빈을 찾지 못해 서버가 뜨지 않는다.
 */
@Component
@Profile("local")
class LocalMemberResolver implements HandlerMethodArgumentResolver {

    private final MemberRepository members;

    LocalMemberResolver(MemberRepository members) {
        this.members = members;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentMember.class);
    }

    @Override
    public Member resolveArgument(MethodParameter parameter, ModelAndViewContainer container,
            NativeWebRequest request, WebDataBinderFactory binderFactory) {
        String header = request.getHeader("X-Member-Id");
        if (header == null || !header.matches("\\d{1,18}")) {
            throw unknown();
        }
        return members.findById(Long.valueOf(header)).orElseThrow(LocalMemberResolver::unknown);
    }

    private static DomainException unknown() {
        return new DomainException(Kind.UNAUTHENTICATED, "누구인지 알 수 없어요.");
    }
}
