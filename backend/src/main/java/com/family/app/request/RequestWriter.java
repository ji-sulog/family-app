package com.family.app.request;

import java.time.Clock;
import java.util.List;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.FamilyClosing;
import com.family.app.member.FamilyRepository;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;
import com.family.app.member.Role;

import com.family.app.push.Notice;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 요청 저장만 맡는다. 제약 위반으로 롤백돼도 호출한 쪽(RequestService)은 이어서 조회할 수 있다. */
@Component
class RequestWriter {

    private final FamilyRequestRepository requests;
    private final MemberRepository members;
    private final FamilyRepository families;
    private final FamilyClosing closing;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    RequestWriter(FamilyRequestRepository requests, MemberRepository members, FamilyRepository families,
            FamilyClosing closing, ApplicationEventPublisher events, Clock clock) {
        this.requests = requests;
        this.members = members;
        this.families = families;
        this.closing = closing;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    RequestView save(Member requester, AllowanceSubmit cmd) {
        holdFamily(requester);
        return save(FamilyRequest.allowance(requester,
                keepersOf(requester), cmd.reason(), cmd.amount(), cmd.neededBy(), previous(cmd.previousRequestId()),
                cmd.idempotencyKey(), clock.instant()));
    }

    @Transactional
    RequestView save(Member requester, VisibilitySubmit cmd) {
        holdFamily(requester);
        // 올린 구성원을 잠가 두 번 동시에 올려도 하나만 남긴다
        members.findByIdForUpdate(requester.getId());
        if (requests.existsByRequesterIdAndTypeAndStatus(requester.getId(), RequestType.VISIBILITY, RequestStatus.PENDING)) {
            throw new DomainException(Kind.CONFLICT, "이미 올린 요청이 있어요. 살림지기의 답을 기다려주세요.");
        }
        return save(FamilyRequest.visibility(requester, keepersOf(requester), cmd.reason(),
                previous(cmd.previousRequestId()), cmd.idempotencyKey(), clock.instant()));
    }

    @Transactional
    RequestView save(Member requester, AgendaSubmit cmd) {
        holdFamily(requester);
        List<Member> approvers = members.findAllById(cmd.approverIds());
        if (approvers.size() != cmd.approverIds().size()) {
            throw new DomainException(Kind.INVALID, "우리 가족만 결정할 사람으로 고를 수 있어요.");
        }
        return save(FamilyRequest.agenda(requester, approvers, cmd.title(), cmd.reason(), cmd.openToFamily(),
                previous(cmd.previousRequestId()), cmd.idempotencyKey(), clock.instant()));
    }

    @Transactional
    RequestView save(Member requester, ClosureSubmit cmd) {
        // 살림지기 둘이 동시에 올려도 하나만 남긴다
        families.findByIdForUpdate(requester.getFamilyId());
        requireHere(requester);
        if (closing.closesAt(requester.getFamilyId()).isPresent()
                || requests.existsByFamilyIdAndTypeAndStatus(requester.getFamilyId(), RequestType.CLOSURE, RequestStatus.PENDING)) {
            throw new DomainException(Kind.CONFLICT, "이미 탈퇴하기로 했거나, 답을 기다리는 탈퇴 요청이 있어요.");
        }
        return save(FamilyRequest.closure(requester, closing.otherKeepers(requester), cmd.reason(),
                previous(cmd.previousRequestId()), cmd.idempotencyKey(), clock.instant()));
    }

    /** 저장하는 동안 구성원이 나가지 못하게 한다. 나간 사람이 결정자로 남으면 그 요청은 끝나지 않는다. */
    private void holdFamily(Member requester) {
        families.findByIdForShare(requester.getFamilyId());
        requireHere(requester);
    }

    private void requireHere(Member requester) {
        if (!members.existsByIdAndLeftAtIsNull(requester.getId())) {
            throw new DomainException(Kind.UNAUTHENTICATED, "다시 로그인해주세요.");
        }
    }

    private RequestView save(FamilyRequest request) {
        if (request.getPreviousRequestId() != null && requests.existsByPreviousRequestId(request.getPreviousRequestId())) {
            throw new DomainException(Kind.CONFLICT, "이미 다시 올린 요청이에요. 요청함에서 확인해주세요.");
        }
        requests.saveAndFlush(request);
        events.publishEvent(new Notice(request.getApprovers().stream().map(a -> a.getMember().getId()).toList(),
                request.getRequester().getName() + ": " + request.getType().label() + "을 올렸어요", "/request/" + request.getId()));
        return RequestView.of(request, request.getRequester());
    }

    private List<Member> keepersOf(Member requester) {
        return members.findByFamilyIdAndRoleAndLeftAtIsNullOrderById(requester.getFamilyId(), Role.KEEPER);
    }

    /** 앞 요청을 잠가 두 기기에서 동시에 다시 올려도 하나만 남긴다. */
    private FamilyRequest previous(Long id) {
        return id == null ? null : requests.findByIdForUpdate(id)
                .orElseThrow(() -> new DomainException(Kind.INVALID, "거절됐거나 거둔 내 요청만 다시 올릴 수 있어요."));
    }
}
