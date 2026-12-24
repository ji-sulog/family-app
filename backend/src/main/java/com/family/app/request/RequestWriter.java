package com.family.app.request;

import java.time.Clock;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;
import com.family.app.member.Role;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 요청 저장만 맡는다. 제약 위반으로 롤백돼도 호출한 쪽(RequestService)은 이어서 조회할 수 있다. */
@Component
class RequestWriter {

    private final FamilyRequestRepository requests;
    private final MemberRepository members;
    private final Clock clock;

    RequestWriter(FamilyRequestRepository requests, MemberRepository members, Clock clock) {
        this.requests = requests;
        this.members = members;
        this.clock = clock;
    }

    @Transactional
    RequestView save(Member child, AllowanceSubmit cmd) {
        return save(FamilyRequest.allowance(child,
                members.findByFamilyIdAndRoleOrderById(child.getFamilyId(), Role.PARENT),
                cmd.reason(), cmd.amount(), cmd.neededBy(), previous(cmd.previousRequestId()),
                cmd.idempotencyKey(), clock.instant()));
    }

    private RequestView save(FamilyRequest request) {
        return RequestView.of(requests.saveAndFlush(request));
    }

    private FamilyRequest previous(Long id) {
        return id == null ? null : requests.findById(id)
                .orElseThrow(() -> new DomainException(Kind.INVALID, "반려된 내 요청만 다시 올릴 수 있어요."));
    }
}
