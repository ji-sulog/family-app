package com.family.app.push;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.family.app.push.PushSubscriptions.Target;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import jakarta.annotation.PreDestroy;
import tools.jackson.databind.json.JsonMapper;

/**
 * 커밋된 뒤에, 다른 스레드에서 보낸다. 되돌아간 결재를 알리지 않고, 푸시 서비스가 느려도 결재를 붙잡지 않는다.
 * shortcut: 보내기 직전에 서버가 꺼지면 그 알림은 사라진다. 앱을 열면 보이므로 괜찮다. 꼭 전해야 하면 보낼 것을 표에 먼저 적는다.
 */
@Component
class PushSender {

    private static final Logger log = LoggerFactory.getLogger(PushSender.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final PushSubscriptions subscriptions;
    private final PushKeys keys;
    private final JsonMapper json;
    private final Clock clock;
    private final String contact;
    private final SecureRandom random = new SecureRandom();
    // 받은 주소로 다시 보내라는 답(리다이렉트)은 따르지 않는다. 그러면 허용한 주소만 부른다는 확인이 소용없다
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).followRedirects(HttpClient.Redirect.NEVER).build();
    private final ExecutorService workers = Executors.newFixedThreadPool(4, Thread.ofPlatform().daemon().name("push-", 0).factory());

    PushSender(PushSubscriptions subscriptions, PushKeys keys, JsonMapper json, Clock clock, @Value("${app.push-contact}") String contact) {
        this.subscriptions = subscriptions;
        this.keys = keys;
        this.json = json;
        this.clock = clock;
        this.contact = contact;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(Notice notice) {
        notice.memberIds().forEach(id -> workers.execute(() -> send(id, notice)));
    }

    private void send(Long memberId, Notice notice) {
        try {
            byte[] text = json.writeValueAsBytes(Map.of("text", notice.text(), "path", notice.path()));
            for (Target target : subscriptions.of(memberId)) {
                send(target, text);
            }
        } catch (RuntimeException e) {
            log.warn("알림을 보내지 못했다", e);
        }
    }

    private void send(Target target, byte[] text) {
        try {
            int status = http.send(request(target, text), HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status == 404 || status == 410) {
                subscriptions.forget(target.endpoint()); // 브라우저에서 알림을 껐거나 앱을 지웠다
            } else if (status >= 300) {
                log.warn("푸시 서비스가 거절했다: {} {}", URI.create(target.endpoint()).getHost(), status);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            // 주소에는 그 기기에 알림을 보낼 수 있는 값이 들어 있어 적지 않는다
            log.warn("알림을 보내지 못했다: {}", e.toString().replace(target.endpoint(), "(주소)"));
        }
    }

    private HttpRequest request(Target target, byte[] text) throws GeneralSecurityException {
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        byte[] body = PushCrypto.encrypt(text, Base64.getUrlDecoder().decode(target.publicKey()),
                Base64.getUrlDecoder().decode(target.authSecret()), PushCrypto.newKeys(), salt);
        URI uri = URI.create(target.endpoint());
        String claims = json.writeValueAsString(Map.of("aud", uri.getScheme() + "://" + uri.getAuthority(),
                "exp", clock.instant().plus(Duration.ofHours(12)).getEpochSecond(), "sub", contact));
        return HttpRequest.newBuilder(uri).timeout(TIMEOUT)
                .header("Authorization", "vapid t=" + PushCrypto.sign(claims, keys.privateKey()) + ", k=" + keys.publicKey())
                .header("Content-Encoding", "aes128gcm").header("TTL", "86400").header("Urgency", "high")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
    }

    @PreDestroy
    void stop() {
        workers.shutdown();
    }
}
