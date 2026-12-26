package com.family.app.request;

import com.family.app.member.FamilyClosing;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;
import com.family.app.member.Role;
import com.family.app.push.Notice;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** 살림지기가 모두 승인하면 우리 집을 지울 날을 정한다. */
@Component
class ClosureRequestHandler implements RequestHandler {

    private final FamilyClosing closing;
    private final MemberRepository members;
    private final ApplicationEventPublisher events;

    ClosureRequestHandler(FamilyClosing closing, MemberRepository members, ApplicationEventPublisher events) {
        this.closing = closing;
        this.members = members;
        this.events = events;
    }

    @Override
    public RequestType supports() {
        return RequestType.CLOSURE;
    }

    @Override
    public void onApproved(FamilyRequest request) {
        Long familyId = request.getRequester().getFamilyId();
        closing.schedule(familyId);
        // 결정에 함께하지 않은 구성원도 남기고 싶은 것을 챙길 수 있게 알린다
        events.publishEvent(new Notice(members.findByFamilyIdAndRoleAndLeftAtIsNullOrderById(familyId, Role.MEMBER).stream()
                .map(Member::getId).toList(), "우리 집 기록이 7일 뒤에 지워져요", "/"));
    }
}
