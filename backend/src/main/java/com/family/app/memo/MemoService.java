package com.family.app.memo;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/** 트랜잭션은 저장소의 메서드마다 하나씩 열린다. 여러 표를 함께 바꾸는 일이 없어서 따로 묶지 않는다. */
@Service
class MemoService {

    record MemoView(Long id, String body, int version, Instant writtenAt) {

        static MemoView of(Memo d) {
            return new MemoView(d.getId(), d.getBody(), d.getVersion(), d.getWrittenAt());
        }
    }

    record MemoPage(List<MemoView> entries, boolean hasMore) {
    }

    private static final int PAGE_SIZE = 30;

    private final MemoRepository memos;
    private final Clock clock;

    MemoService(MemoRepository memos, Clock clock) {
        this.memos = memos;
        this.clock = clock;
    }

    /**
     * 같은 키가 이미 있으면 먼저 저장된 메모를 돌려준다.
     * 여기에 트랜잭션을 걸면 제약 위반 뒤 rollback-only가 되어 그 메모를 돌려줄 수 없다.
     */
    MemoView submit(Member me, MemoWrite cmd) {
        try {
            return MemoView.of(memos.saveAndFlush(new Memo(me, cmd.body(), cmd.idempotencyKey(), clock.instant())));
        } catch (DataIntegrityViolationException e) {
            Memo existing = memos.findByIdempotencyKey(cmd.idempotencyKey().toString()).orElseThrow(() -> e);
            if (!existing.isWrittenBy(me)) {
                throw new DomainException(Kind.CONFLICT, "메모 쓰기를 다시 열고 저장해주세요.");
            }
            return MemoView.of(existing);
        }
    }

    MemoPage list(Member me, long before) {
        List<Memo> found = memos.findByMemberIdAndIdLessThanOrderByIdDesc(me.getId(), before, Limit.of(PAGE_SIZE + 1));
        return new MemoPage(found.stream().limit(PAGE_SIZE).map(MemoView::of).toList(), found.size() > PAGE_SIZE);
    }

    /** 남의 메모와 없는 메모에 같은 말로 답한다. 말이 다르면 그런 메모가 있다는 것을 알려준다. */
    MemoView get(Member me, Long id) {
        return memos.findById(id).filter(d -> d.isWrittenBy(me)).map(MemoView::of)
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "메모를 찾을 수 없어요. 지워졌을 수 있어요."));
    }

    /** 답을 못 받고 다시 보냈으면 이미 고쳐져 있다. 그때는 내용이 같으므로 거절하지 않는다. */
    MemoView edit(Member me, Long id, MemoEdit cmd) {
        boolean edited = memos.edit(id, me.getId(), cmd.version(), cmd.body()) == 1;
        MemoView now = get(me, id);
        if (!edited && !now.body().equals(cmd.body())) {
            throw new DomainException(Kind.CONFLICT, "다른 기기에서 먼저 고친 메모예요. 적은 글을 복사해두고 다시 열어주세요.");
        }
        return now;
    }

    /** 이미 지웠거나 남의 메모면 아무 일도 하지 않는다. */
    void remove(Member me, Long id) {
        memos.remove(id, me.getId());
    }
}
