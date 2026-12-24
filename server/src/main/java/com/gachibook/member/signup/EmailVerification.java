package com.gachibook.member.signup;

import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.login.SecretTokens;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;

/** 가입하려는 이메일의 인증 상태 (004 data-model 3장). 새 코드는 저장소의 쿼리로 넣는다 */
@Entity
public class EmailVerification {

    static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    static final Duration VERIFIED_LIFETIME = Duration.ofMinutes(30);
    private static final int MAX_FAILURES = 5;

    @Id
    @Column(length = LoginEmail.MAX_LENGTH)
    private String email;

    @Column(length = 100)
    private String codeHash;

    @Column(nullable = false)
    private Instant codeExpiresAt;

    @Column(nullable = false)
    private int failureCount;

    private byte[] verifiedTokenHash;

    private Instant verifiedExpiresAt;

    protected EmailVerification() {
    }

    /** 코드를 더 확인할 수 있는지 여부 */
    boolean acceptsCode(Instant now) {
        return codeHash != null && failureCount < MAX_FAILURES && now.isBefore(codeExpiresAt);
    }

    void recordFailure() {
        this.failureCount++;
    }

    /** 코드 확인을 마침. 코드는 다시 쓸 수 없다 */
    void verify(String token, Instant now) {
        this.codeHash = null;
        this.verifiedTokenHash = SecretTokens.hash(token);
        this.verifiedExpiresAt = now.plus(VERIFIED_LIFETIME);
    }

    boolean isVerifiedBy(String token, Instant now) {
        return verifiedTokenHash != null && now.isBefore(verifiedExpiresAt)
                && MessageDigest.isEqual(verifiedTokenHash, SecretTokens.hash(token));
    }

    String getCodeHash() {
        return codeHash;
    }
}
