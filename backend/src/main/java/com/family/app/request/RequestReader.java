package com.family.app.request;

import java.time.Clock;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(readOnly = true)
public class RequestReader {

    /** shortcut: 끝난 요청은 최근 100건만 보여준다. 더 옛날 것도 찾아야 하면 페이지를 나눈다. */
    private static final Limit LATEST = Limit.of(100);

    private final FamilyRequestRepository requests;
    private final Clock clock;

    RequestReader(FamilyRequestRepository requests, Clock clock) {
        this.requests = requests;
        this.clock = clock;
    }

    List<RequestView> list(Member me) {
        return find(me.getFamilyId(), me.getId(), me.isKeeper()).map(r -> RequestView.of(r, me)).toList();
    }

    /** 한 집의 요청과 결정 이력. 누가 보는지는 부르는 쪽이 확인한다. */
    public List<RequestView> everything(Long familyId) {
        return find(familyId, null, true).map(r -> RequestView.of(r, false)).toList();
    }

    /** 대기 중인 요청은 아직 할 일이므로 건수를 자르지 않는다. 최근 것부터 돌려준다. */
    private Stream<FamilyRequest> find(Long familyId, Long memberId, boolean seesAll) {
        return Stream.of(
                        requests.findVisible(familyId, memberId, seesAll, EnumSet.of(RequestStatus.PENDING), Limit.unlimited()),
                        requests.findVisible(familyId, memberId, seesAll, EnumSet.complementOf(EnumSet.of(RequestStatus.PENDING)), LATEST))
                .flatMap(List::stream)
                .distinct() // 두 조회 사이에 결정되면 양쪽에 모두 나온다
                .sorted(Comparator.comparing(FamilyRequest::getId).reversed());
    }

    RequestView get(Member me, Long id) {
        return requests.findById(id).filter(r -> r.isVisibleTo(me)).map(r -> RequestView.of(r, me))
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "요청을 찾을 수 없어요."));
    }

    Optional<RequestView> findByKey(Member me, UUID idempotencyKey) {
        return requests.findByIdempotencyKey(idempotencyKey.toString()).map(r -> RequestView.of(r, me));
    }

    /** 올린 사람이 끝난 결과를 열어봤다고 남긴다. 남의 요청이나 아직 대기인 요청이면 아무 일도 하지 않는다. */
    @Transactional
    void markResultSeen(Member me, Long id) {
        requests.markResultSeen(id, me.getId(), clock.instant());
    }
}
