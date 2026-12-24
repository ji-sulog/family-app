package com.family.app.request;

import java.util.UUID;
import java.util.function.Supplier;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class RequestService {

    private final RequestWriter writer;
    private final RequestReader reader;

    RequestService(RequestWriter writer, RequestReader reader) {
        this.writer = writer;
        this.reader = reader;
    }

    public RequestView submit(Member me, AllowanceSubmit cmd) {
        return submit(me, cmd.idempotencyKey(), () -> writer.save(me, cmd));
    }

    public RequestView submit(Member me, AgendaSubmit cmd) {
        return submit(me, cmd.idempotencyKey(), () -> writer.save(me, cmd));
    }

    public RequestView submit(Member me, VisibilitySubmit cmd) {
        return submit(me, cmd.idempotencyKey(), () -> writer.save(me, cmd));
    }

    /**
     * 같은 키가 이미 있으면 에러 대신 먼저 저장된 요청을 돌려준다.
     * 여기에 트랜잭션을 걸면 제약 위반 뒤 rollback-only가 되어 기존 요청을 돌려줄 수 없다.
     */
    private RequestView submit(Member me, UUID key, Supplier<RequestView> save) {
        try {
            return save.get();
        } catch (DataIntegrityViolationException e) {
            RequestView existing = reader.findByKey(key).orElseThrow(() -> e);
            if (!existing.requesterId().equals(me.getId())) {
                throw new DomainException(Kind.CONFLICT, "요청 화면을 다시 열고 올려주세요.");
            }
            return existing;
        }
    }
}
