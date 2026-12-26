package com.family.app.push;

import java.net.URI;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Pattern;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.DepartureListener;
import com.family.app.member.Member;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class PushSubscriptions implements DepartureListener {

    record Target(String endpoint, String publicKey, String authSecret) {
    }

    /** 한 사람이 켤 수 있는 기기 수. 넘으면 오래된 것부터 끊는다. */
    static final int MAX_DEVICES = 10;
    /** 알려진 브라우저의 푸시 서비스. 아무 주소나 받으면 우리 서버가 내부 주소로 요청을 보내게 만들 수 있다. */
    private static final Pattern PUSH_SERVICE = Pattern.compile(
            "fcm\\.googleapis\\.com|([a-z0-9-]+\\.)*push\\.(services\\.mozilla|apple)\\.com|([a-z0-9-]+\\.)+notify\\.windows\\.com");

    private final JdbcClient jdbc;
    private final Clock clock;

    PushSubscriptions(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional
    void turnOn(Member me, Target target) {
        requirePushService(target.endpoint());
        jdbc.sql("""
                INSERT INTO push_subscription (endpoint, member_id, login_version, public_key, auth_secret, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (endpoint) DO UPDATE SET member_id = excluded.member_id, login_version = excluded.login_version,
                  public_key = excluded.public_key, auth_secret = excluded.auth_secret, updated_at = excluded.updated_at
                """).params(target.endpoint(), me.getId(), me.getLoginVersion(), target.publicKey(), target.authSecret(),
                clock.instant().atOffset(ZoneOffset.UTC)).update();
        jdbc.sql("""
                DELETE FROM push_subscription WHERE member_id = ? AND endpoint NOT IN
                  (SELECT endpoint FROM push_subscription WHERE member_id = ? ORDER BY updated_at DESC LIMIT ?)
                """).params(me.getId(), me.getId(), MAX_DEVICES).update();
    }

    private static void requirePushService(String endpoint) {
        URI uri;
        try {
            uri = URI.create(endpoint);
        } catch (IllegalArgumentException e) {
            uri = URI.create("");
        }
        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getPort() != -1 || uri.getUserInfo() != null
                || !PUSH_SERVICE.matcher(uri.getHost()).matches()) {
            throw new DomainException(Kind.INVALID, "이 브라우저에서는 알림을 켤 수 없어요.");
        }
    }

    void turnOff(Member me, String endpoint) {
        jdbc.sql("DELETE FROM push_subscription WHERE endpoint = ? AND member_id = ?").params(endpoint, me.getId()).update();
    }

    void forget(String endpoint) {
        jdbc.sql("DELETE FROM push_subscription WHERE endpoint = ?").param(endpoint).update();
    }

    /** 지금도 로그인되어 있는 기기만 */
    List<Target> of(Long memberId) {
        return jdbc.sql("""
                SELECT s.endpoint, s.public_key, s.auth_secret FROM push_subscription s
                JOIN member m ON m.id = s.member_id AND m.login_version = s.login_version WHERE s.member_id = ?
                """).param(memberId).query((rs, n) -> new Target(rs.getString(1), rs.getString(2), rs.getString(3))).list();
    }

    @Override
    public void onLeave(Member member) {
        jdbc.sql("DELETE FROM push_subscription WHERE member_id = ?").param(member.getId()).update();
    }

    @Override
    public void onFamilyDelete(Long familyId) {
        jdbc.sql("DELETE FROM push_subscription WHERE member_id IN (SELECT id FROM member WHERE family_id = ?)").param(familyId).update();
    }
}
