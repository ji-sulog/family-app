package com.family.app.push;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import static java.nio.charset.StandardCharsets.UTF_8;

/** 웹 푸시 표준의 암호화(RFC 8291)와 서명(RFC 8292). 푸시 서비스는 내용을 읽을 수 없고 받는 브라우저만 푼다. */
final class PushCrypto {

    static final Base64.Encoder BASE64 = Base64.getUrlEncoder().withoutPadding();
    private static final int RECORD_SIZE = 4096;

    static KeyPair newKeys() throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    /** @param once 이 메시지에만 쓰고 버리는 열쇠 */
    static byte[] encrypt(byte[] text, byte[] receiver, byte[] authSecret, KeyPair once, byte[] salt) throws GeneralSecurityException {
        ECPublicKey sender = (ECPublicKey) once.getPublic();
        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(once.getPrivate());
        agreement.doPhase(publicKey(receiver, sender), true);

        byte[] senderPoint = point(sender);
        byte[] seed = hkdf(authSecret, agreement.generateSecret(), join("WebPush: info\0".getBytes(UTF_8), receiver, senderPoint), 32);
        byte[] key = hkdf(salt, seed, "Content-Encoding: aes128gcm\0".getBytes(UTF_8), 16);
        byte[] nonce = hkdf(salt, seed, "Content-Encoding: nonce\0".getBytes(UTF_8), 12);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        byte[] header = ByteBuffer.allocate(5).putInt(RECORD_SIZE).put((byte) senderPoint.length).array();
        return join(salt, header, senderPoint, cipher.doFinal(join(text, new byte[] {2}))); // 2는 마지막 조각이라는 표시
    }

    /** ES256으로 서명한 JWT */
    static String sign(String claims, PrivateKey key) throws GeneralSecurityException {
        String body = BASE64.encodeToString("{\"typ\":\"JWT\",\"alg\":\"ES256\"}".getBytes(UTF_8)) + "." + BASE64.encodeToString(claims.getBytes(UTF_8));
        Signature signature = Signature.getInstance("SHA256withECDSAinP1363Format");
        signature.initSign(key);
        signature.update(body.getBytes(UTF_8));
        return body + "." + BASE64.encodeToString(signature.sign());
    }

    /** 압축하지 않은 점: 4, x 32바이트, y 32바이트 */
    static byte[] point(ECPublicKey key) {
        return join(new byte[] {4}, fixed(key.getW().getAffineX()), fixed(key.getW().getAffineY()));
    }

    private static ECPublicKey publicKey(byte[] point, ECPublicKey sameCurve) throws GeneralSecurityException {
        if (point.length != 65 || point[0] != 4) {
            throw new GeneralSecurityException("P-256의 점이 아니다");
        }
        return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(
                new BigInteger(1, Arrays.copyOfRange(point, 1, 33)), new BigInteger(1, Arrays.copyOfRange(point, 33, 65))), sameCurve.getParams()));
    }

    private static byte[] fixed(BigInteger number) {
        byte[] bytes = number.toByteArray(); // 앞에 0이 붙거나 32바이트보다 짧을 수 있다
        byte[] fixed = new byte[32];
        int length = Math.min(bytes.length, 32);
        System.arraycopy(bytes, bytes.length - length, fixed, 32 - length, length);
        return fixed;
    }

    /** 32바이트까지만 만든다. 웹 푸시에는 그만큼만 필요하다. */
    private static byte[] hkdf(byte[] salt, byte[] input, byte[] info, int length) throws GeneralSecurityException {
        return Arrays.copyOf(hmac(hmac(salt, input), join(info, new byte[] {1})), length);
    }

    private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    private static byte[] join(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }

    private PushCrypto() {
    }
}
