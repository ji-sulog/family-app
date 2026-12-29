package com.family.app.helper;

import java.time.Duration;
import java.util.function.Supplier;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 도우미가 답하는 데 걸린 시간과 결과를 적는다. 질문과 묻는 사람은 받지 않는다. 볼 때는 helper_report를 본다. */
@Component
class HelperCalls {

    enum What { FIND, WRITE }

    enum Result { OK, NONE, FAILED }

    private static final Logger log = LoggerFactory.getLogger(HelperCalls.class);

    private final JdbcClient jdbc;

    HelperCalls(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** 맞는 항목이 없으면 work가 NOT_FOUND를 던진다. 하루 횟수를 다 써서 막은 것은 도우미가 실패한 것이 아니라 적지 않는다. */
    <T> T measure(What what, Supplier<T> work) {
        long start = System.nanoTime();
        try {
            T answer = work.get();
            add(what, Result.OK, start);
            return answer;
        } catch (DomainException e) {
            if (e.kind() != Kind.TOO_MANY) {
                add(what, e.kind() == Kind.NOT_FOUND ? Result.NONE : Result.FAILED, start);
            }
            throw e;
        }
    }

    private void add(What what, Result result, long start) {
        try {
            jdbc.sql("INSERT INTO helper_call (kind, result, millis) VALUES (?, ?, ?)")
                    .params(what.name(), result.name(), Duration.ofNanos(System.nanoTime() - start).toMillis()).update();
        } catch (DataAccessException e) {
            log.warn("도우미의 기록을 적지 못했다: {}", e.getClass().getName()); // 기록 때문에 답을 버리지 않는다
        }
    }
}
