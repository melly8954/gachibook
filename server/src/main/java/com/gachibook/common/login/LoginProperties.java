package com.gachibook.common.login;

import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 로그인 설정. 비밀값은 환경 변수로만 받는다 (002 research R3, R7)
 *
 * @param jwtSecret 접근 토큰 서명 키. Base64로 적은 32바이트 이상
 * @param otpEncryptionKey OTP 비밀 값 암호화 키. Base64로 적은 32바이트
 * @param cookieSecure 로그인 쿠키를 HTTPS에서만 보낼지 여부
 */
@ConfigurationProperties("gachibook.login")
public record LoginProperties(String jwtSecret, String otpEncryptionKey, boolean cookieSecure) {

    private static final int KEY_BYTES = 32;

    byte[] jwtSecretBytes() {
        byte[] key = decode(jwtSecret);
        if (key.length < KEY_BYTES) {
            throw new IllegalStateException("환경 변수 JWT_SECRET에 임의 값 32바이트 이상을 Base64로 넣어야 한다");
        }
        return key;
    }

    /** OTP 암호화 키. 32바이트가 아니면 서버를 띄우지 않는다 */
    public byte[] otpEncryptionKeyBytes() {
        byte[] key = decode(otpEncryptionKey);
        if (key.length != KEY_BYTES) {
            throw new IllegalStateException("환경 변수 OTP_ENCRYPTION_KEY에 임의 값 32바이트를 Base64로 넣어야 한다");
        }
        return key;
    }

    // 잘못된 값이 오류 문장으로 로그에 남지 않게 원래 예외를 버림
    private static byte[] decode(String value) {
        try {
            return value == null ? new byte[0] : Base64.getDecoder().decode(value.strip());
        } catch (IllegalArgumentException e) {
            return new byte[0];
        }
    }

    // 비밀값이 로그에 남지 않게 함
    @Override
    public String toString() {
        return "LoginProperties[cookieSecure=" + cookieSecure + "]";
    }
}
