package com.family.app.request;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(readOnly = true)
class RequestReader {

    private final FamilyRequestRepository requests;

    RequestReader(FamilyRequestRepository requests) {
        this.requests = requests;
    }

    /** shortcut: 최근 100건만 보여준다. 이력이 더 쌓이면 페이지를 나눈다. */
    List<RequestView> list(Member me) {
        return requests.findVisible(me.getFamilyId(), me.getId(), me.isParent(), Limit.of(100)).stream()
                .map(RequestView::of).toList();
    }

    RequestView get(Member me, Long id) {
        return requests.findById(id).filter(r -> r.isVisibleTo(me)).map(RequestView::of)
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "요청을 찾을 수 없어요."));
    }

    Optional<RequestView> findByKey(UUID idempotencyKey) {
        return requests.findByIdempotencyKey(idempotencyKey.toString()).map(RequestView::of);
    }
}
