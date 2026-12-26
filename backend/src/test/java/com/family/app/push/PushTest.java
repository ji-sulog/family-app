package com.family.app.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.security.AlgorithmParameters;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;

import com.family.app.IntegrationTest;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** 푸시 서비스 대신 이 PC의 가짜 서버로 보낸다. */
@RecordApplicationEvents
class PushTest extends IntegrationTest {

    // RFC 8291 5장의 예시
    private static final String RECEIVER = "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    private static final String AUTH = "BTBZMqHH6r4Tts7J_aSIgg";

    @Autowired
    ApplicationEvents events;
    private HttpServer service;
    private final BlockingQueue<HttpExchange> received = new LinkedBlockingQueue<>();
    private volatile int answer = 201;

    @BeforeEach
    void startService() throws Exception {
        service = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        service.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(answer, -1);
            exchange.close();
            received.add(exchange);
        });
        service.start();
    }

    @AfterEach
    void stopService() {
        service.stop(0);
    }

    /** 주소 확인을 거치지 않고 넣는다. API로는 이 PC의 주소를 등록할 수 없다. */
    void subscribe(long memberId, int loginVersion) {
        jdbc.update("INSERT INTO push_subscription VALUES (?, ?, ?, ?, ?, now())",
                "http://127.0.0.1:" + service.getAddress().getPort() + "/" + memberId, memberId, loginVersion, RECEIVER, AUTH);
    }

    MvcTestResult ask() {
        return post(MINJUN, "/api/requests/allowance", "{\"idempotencyKey\":\"%s\",\"amount\":3000,\"reason\":\"비밀 선물\"}".formatted(UUID.randomUUID()));
    }

    MvcTestResult turnOn(long memberId, String endpoint) {
        return put(memberId, "/api/push", "{\"endpoint\":\"%s\",\"publicKey\":\"%s\",\"authSecret\":\"%s\"}".formatted(endpoint, RECEIVER, AUTH));
    }

    @Test
    void 표준_문서의_예시와_똑같이_암호화한다() throws Exception {
        AlgorithmParameters curve = AlgorithmParameters.getInstance("EC");
        curve.init(new ECGenParameterSpec("secp256r1"));
        ECParameterSpec p256 = curve.getParameterSpec(ECParameterSpec.class);
        byte[] point = decode("BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8");
        KeyFactory ec = KeyFactory.getInstance("EC");
        KeyPair sender = new KeyPair(
                ec.generatePublic(new ECPublicKeySpec(new ECPoint(new BigInteger(1, Arrays.copyOfRange(point, 1, 33)),
                        new BigInteger(1, Arrays.copyOfRange(point, 33, 65))), p256)),
                ec.generatePrivate(new ECPrivateKeySpec(new BigInteger(1, decode("yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw")), p256)));

        byte[] encrypted = PushCrypto.encrypt("When I grow up, I want to be a watermelon".getBytes(), decode(RECEIVER), decode(AUTH),
                sender, decode("DGv6ra1nlYgDCS1FRnbzlw"));

        assertThat(PushCrypto.BASE64.encodeToString(encrypted)).isEqualTo(
                "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_"
                        + "yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN");
    }

    @Test
    void 요청이_올라오면_결정할_사람의_로그인된_기기에만_서명해서_보낸다() throws Exception {
        subscribe(MOM, 0);
        subscribe(DAD, 9); // 로그아웃된 기기
        subscribe(SEOYEON, 0);

        assertThat(ask()).hasStatusOk();

        HttpExchange sent = received.poll(10, TimeUnit.SECONDS);
        assertThat(sent.getRequestURI().getPath()).isEqualTo("/" + MOM);
        assertThat(sent.getRequestHeaders().getFirst("Content-Encoding")).isEqualTo("aes128gcm");
        String authorization = sent.getRequestHeaders().getFirst("Authorization");
        assertThat(authorization).startsWith("vapid t=").endsWith(", k=" + jdbc.queryForObject("SELECT public_key FROM push_key", String.class));
        String[] jwt = authorization.substring(8, authorization.indexOf(',')).split("\\.");
        assertThat(new String(decode(jwt[1]))).contains("\"aud\":\"http://127.0.0.1:" + service.getAddress().getPort() + "\"");
        assertThat(received.poll(1, TimeUnit.SECONDS)).isNull();
    }

    @Test
    void 알림에는_금액과_이유와_편지_내용을_넣지_않는다() throws Exception {
        ask();
        post(MOM, "/api/letters", "{\"idempotencyKey\":\"%s\",\"body\":\"비밀 이야기\",\"recipientIds\":[3]}".formatted(UUID.randomUUID()));
        Long id = jdbc.queryForObject("SELECT id FROM family_request", Long.class);
        post(MOM, "/api/requests/" + id + "/decision", "{\"decision\":\"REJECTED\",\"comment\":\"비밀 까닭\"}");
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB), "jpeg", jpeg);
        post(MINJUN, "/api/photos", "{\"idempotencyKey\":\"%s\",\"caption\":\"비밀 사진\",\"jpeg\":\"%s\"}"
                .formatted(UUID.randomUUID(), Base64.getEncoder().encodeToString(jpeg.toByteArray())));

        assertThat(events.stream(Notice.class)).extracting(Notice::memberIds, Notice::text).containsExactly(
                tuple(List.of(MOM, DAD), "민준: 용돈 요청을 올렸어요"),
                tuple(List.of(MINJUN), "엄마: 편지를 보냈어요"),
                tuple(List.of(MINJUN), "용돈 요청이 거절됐어요"),
                tuple(List.of(MOM, DAD, SEOYEON), "민준: 사진을 올렸어요"));
    }

    @Test
    void 더는_없는_기기는_지우고_잠깐_실패한_기기는_남긴다() throws Exception {
        subscribe(MOM, 0);
        answer = 500;
        ask();
        received.poll(10, TimeUnit.SECONDS);
        assertThat(count("push_subscription")).isEqualTo(1);

        answer = 410;
        ask();
        received.poll(10, TimeUnit.SECONDS);
        for (int i = 0; i < 50 && count("push_subscription") > 0; i++) {
            Thread.sleep(100);
        }
        assertThat(count("push_subscription")).isZero();
    }

    @Test
    void 푸시_서비스가_아닌_주소로는_보내지_않는다() {
        for (String wrong : List.of("http://127.0.0.1/x", "https://localhost/x", "https://169.254.169.254/latest", "http://fcm.googleapis.com/x",
                "https://fcm.googleapis.com.evil.com/x", "https://evilfcm.googleapis.com/x", "https://fcm.googleapis.com:8443/x",
                "https://a@fcm.googleapis.com/x", "https://evil.com/fcm.googleapis.com", "https://evilpush.apple.com/x", "엉뚱한 값", "")) {
            assertThat(turnOn(MOM, wrong)).as(wrong).hasStatus(400);
        }
        for (String right : List.of("https://fcm.googleapis.com/fcm/send/a:b", "https://updates.push.services.mozilla.com/wpush/v2/a",
                "https://web.push.apple.com/a", "https://wns2-pn1p.notify.windows.com/w/?token=a")) {
            assertThat(turnOn(MOM, right)).as(right).hasStatus(204);
        }
    }

    @Test
    void 한_브라우저의_알림은_마지막에_켠_사람에게만_가고_남의_것은_끌_수_없다() {
        String phone = "https://fcm.googleapis.com/fcm/send/phone";
        turnOn(MOM, phone);
        turnOn(DAD, phone);
        assertThat(jdbc.queryForList("SELECT member_id FROM push_subscription", Long.class)).containsExactly(DAD);

        post(MOM, "/api/push/off", "{\"endpoint\":\"%s\"}".formatted(phone));
        assertThat(count("push_subscription")).isEqualTo(1);
        post(DAD, "/api/push/off", "{\"endpoint\":\"%s\"}".formatted(phone));
        assertThat(count("push_subscription")).isZero();
    }

    @Test
    void 한_사람이_켤_수_있는_기기는_열_대까지다() {
        for (int i = 0; i < 12; i++) {
            turnOn(MOM, "https://fcm.googleapis.com/fcm/send/" + i);
        }
        assertThat(count("push_subscription")).isEqualTo(10);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM push_subscription WHERE endpoint LIKE '%/11'", Integer.class)).isEqualTo(1);
    }

    private static byte[] decode(String text) {
        return Base64.getUrlDecoder().decode(text);
    }
}
