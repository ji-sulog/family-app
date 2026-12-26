package com.family.app.request;

import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;
import com.family.app.push.Notice;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DecisionService {

    private final FamilyRequestRepository requests;
    private final Map<RequestType, RequestHandler> handlers;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    DecisionService(FamilyRequestRepository requests, List<RequestHandler> handlers, ApplicationEventPublisher events, Clock clock) {
        this.requests = requests;
        this.handlers = handlers.stream().collect(Collectors.toMap(RequestHandler::supports, Function.identity()));
        this.events = events;
        this.clock = clock;
        if (!this.handlers.keySet().containsAll(EnumSet.allOf(RequestType.class))) {
            throw new IllegalStateException("핸들러가 없는 요청 종류가 있다: " + this.handlers.keySet());
        }
    }

    /** 요청 행을 먼저 잠근 뒤 상태를 확인한다. 승인과 핸들러 실행은 한 트랜잭션이라 함께 성공하거나 함께 취소된다. */
    @Transactional
    public RequestView decide(Member me, Long requestId, Decision decision, String comment) {
        FamilyRequest request = lock(me, requestId);
        request.decide(me, decision, comment, clock.instant());
        if (request.isApproved()) {
            handlers.get(request.getType()).onApproved(request);
        }
        if (request.getStatus() != RequestStatus.PENDING) {
            events.publishEvent(new Notice(List.of(request.getRequester().getId()),
                    request.getType().label() + "이 " + (request.isApproved() ? "승인됐어요" : "거절됐어요"), "/request/" + requestId));
        }
        return RequestView.of(request, me);
    }

    /** 결정과 같은 행을 잠근다. 거두기와 승인이 동시에 와도 하나만 반영된다. */
    @Transactional
    public RequestView withdraw(Member me, Long requestId) {
        FamilyRequest request = lock(me, requestId);
        request.withdraw(me);
        // 스스로 거둔 것이라 새 결과로 알릴 것이 없다
        requests.markResultSeen(requestId, me.getId(), clock.instant());
        return RequestView.of(request, me);
    }

    private FamilyRequest lock(Member me, Long requestId) {
        return requests.findByIdForUpdate(requestId).filter(r -> r.isVisibleTo(me))
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "요청을 찾을 수 없어요."));
    }
}
