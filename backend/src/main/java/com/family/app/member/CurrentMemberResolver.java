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
            // 같은 브라우저의 다른 탭에서 사람을 바꾸면 쿠키도 함께 바뀐다. 아빠 화면에서 올린 글이 아이 이름으로 저장되지 않게 한다
            String actingAs = request.getHeader("X-Acting-As");
            if (actingAs != null && !actingAs.equals(login.id().toString())) {
                throw new DomainException(Kind.SWITCHED, "다른 탭에서 쓰는 사람이 바뀌었어요.");
            }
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
