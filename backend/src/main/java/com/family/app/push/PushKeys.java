package com.family.app.push;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 서버의 푸시 열쇠. 배포할 때 따로 만들 것이 없게 처음 켤 때 만들어 DB에 둔다. */
@Component
class PushKeys {

    private final String publicKey;
    private final PrivateKey privateKey;

    PushKeys(JdbcClient jdbc) throws GeneralSecurityException {
        KeyPair fresh = PushCrypto.newKeys();
        // 이미 있으면 그대로 둔다. 서버 두 대가 동시에 켜져도 같은 열쇠를 쓴다
        jdbc.sql("INSERT INTO push_key (id, public_key, private_key) VALUES (1, ?, ?) ON CONFLICT DO NOTHING")
                .params(PushCrypto.BASE64.encodeToString(PushCrypto.point((ECPublicKey) fresh.getPublic())),
                        PushCrypto.BASE64.encodeToString(fresh.getPrivate().getEncoded())).update();
        this.publicKey = jdbc.sql("SELECT public_key FROM push_key").query(String.class).single();
        this.privateKey = KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(
                Base64.getUrlDecoder().decode(jdbc.sql("SELECT private_key FROM push_key").query(String.class).single())));
    }

    String publicKey() {
        return publicKey;
    }

    PrivateKey privateKey() {
        return privateKey;
    }
}
