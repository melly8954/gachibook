package com.gachibook.operator.auth;

import com.eatthepath.otp.HmacOneTimePasswordGenerator;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.apache.commons.codec.binary.Base32;
import org.springframework.stereotype.Service;

/** 인증 앱의 코드(TOTP, RFC 6238) 계산과 확인 (002 research R7) */
@Service
public class TotpService {

    private static final int SECRET_BYTES = 20;
    private static final int DIGITS = 6;
    private static final int STEP_SECONDS = 30;
    // 휴대폰과 서버의 시계 오차 허용
    private static final int ALLOWED_DRIFT = 1;
    private static final String ISSUER = "GachiBook";

    private final SecureRandom random = new SecureRandom();
    private final HmacOneTimePasswordGenerator generator = new HmacOneTimePasswordGenerator(DIGITS);

    byte[] newSecret() {
        byte[] secret = new byte[SECRET_BYTES];
        random.nextBytes(secret);
        return secret;
    }

    /**
     * 코드가 맞는 시간 칸 찾기
     *
     * @param lastUsedStep 마지막으로 쓴 칸. 한 번 쓴 코드를 다시 받지 않게 그보다 뒤만 본다. 쓴 적이 없으면 null
     */
    Optional<Long> findStep(byte[] secret, String code, Instant now, Long lastUsedStep) {
        long current = Math.floorDiv(now.getEpochSecond(), STEP_SECONDS);
        for (long step = Math.max(0, current - ALLOWED_DRIFT); step <= current + ALLOWED_DRIFT; step++) {
            if ((lastUsedStep == null || step > lastUsedStep) && matches(secret, code, step)) {
                return Optional.of(step);
            }
        }
        return Optional.empty();
    }

    private boolean matches(byte[] secret, String code, long step) {
        // 인증 앱 가운데 다른 알고리즘을 무시하는 것이 있어 SHA-1 사용
        SecretKey key = new SecretKeySpec(secret, "HmacSHA1");
        try {
            String expected = generator.generateOneTimePasswordString(key, step, Locale.ROOT);
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                    code.getBytes(StandardCharsets.UTF_8));
        } catch (InvalidKeyException e) {
            throw new IllegalStateException("OTP 비밀 값을 쓸 수 없음", e);
        }
    }

    /** 인증 앱에 직접 입력할 키 */
    String manualKey(byte[] secret) {
        return new Base32().encodeToString(secret);
    }

    /** 인증 앱이 QR 코드로 읽는 주소 */
    String otpauthUri(String email, byte[] secret) {
        // 주소의 경로에서는 +가 공백이 아니라 글자 그대로라 %20으로 바꿈
        String account = URLEncoder.encode(email, StandardCharsets.UTF_8).replace("+", "%20");
        return "otpauth://totp/%s:%s?secret=%s&issuer=%s&algorithm=SHA1&digits=%d&period=%d"
                .formatted(ISSUER, account, manualKey(secret), ISSUER, DIGITS, STEP_SECONDS);
    }
}
