package com.family.app.letter;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Member;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class LetterService {

    private final LetterWriter writer;
    private final LetterReader reader;

    LetterService(LetterWriter writer, LetterReader reader) {
        this.writer = writer;
        this.reader = reader;
    }

    /**
     * 같은 키가 이미 있으면 먼저 저장된 편지를 돌려준다.
     * 여기에 트랜잭션을 걸면 제약 위반 뒤 rollback-only가 되어 그 편지를 돌려줄 수 없다.
     */
    public LetterView submit(Member me, LetterSend cmd) {
        try {
            return writer.save(me, cmd);
        } catch (DataIntegrityViolationException e) {
            LetterView existing = reader.findByKey(me, cmd.idempotencyKey()).orElseThrow(() -> e);
            // 받은 사람도 읽을 수는 있지만, 그 키로 보낸 사람은 아니다
            if (!existing.envelope().senderId().equals(me.getId())) {
                throw new DomainException(Kind.CONFLICT, "편지 쓰기를 다시 열고 보내주세요.");
            }
            return existing;
        }
    }
}
