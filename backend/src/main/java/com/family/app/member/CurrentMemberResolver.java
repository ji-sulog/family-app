package com.family.app.member;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;

import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** 세션에는 LoginMember만 있다. 역할과 공개 범위는 요청마다 DB에서 읽으므로 바뀌면 바로 적용된다. */
@Component
class CurrentMemberResolver implements HandlerMethodArgumentResolver {

    private final MemberRepository members;

    CurrentMemberResolver(MemberRepository members) {
        this.members = members;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentMember.class);
    }

    @Override
    public Member resolveArgument(MethodParameter parameter, ModelAndViewContainer container,
            NativeWebRequest request, WebDataBinderFactory binderFactory) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof LoginMember login) {
            return members.findById(login.id())
                    .filter(m -> m.getLoginVersion() == login.loginVersion())
                    .orElseThrow(CurrentMemberResolver::unknown);
        }
        throw unknown();
    }

    private static DomainException unknown() {
        return new DomainException(Kind.UNAUTHENTICATED, "다시 로그인해주세요.");
    }
}
