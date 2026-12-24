package com.gachibook.operator.auth;

import com.gachibook.operator.account.OperatorAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;
import org.springframework.data.domain.Persistable;

/**
 * 운영자의 로그인 기록 (002 data-model 2장)
 *
 * <p>마지막 사용 시각은 갱신 쿼리로만 바꾸므로, 다른 값을 저장할 때 덮지 않게 바뀐 열만 저장한다.
 */
@Entity
@DynamicUpdate
public class OperatorSession implements Persistable<UUID> {

    // 002 research R2, R3
    static final Duration OTP_TIMEOUT = Duration.ofMinutes(5);
    static final Duration IDLE_TIMEOUT = Duration.ofMinutes(30);
    static final Duration MAX_AGE = Duration.ofHours(12);

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private long operatorId;

    @Column(nullable = false, updatable = false, unique = true)
    private byte[] refreshTokenHash;

    @Column(nullable = false)
    private int sessionEpoch;

    @Column(nullable = false)
    private boolean otpVerified;

    private byte[] pendingOtpSecret;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant lastUsedAt;

    @Column(nullable = false, updatable = false)
    private Instant expiresAt;

    // ID를 직접 정하므로 알려 주지 않으면 저장할 때마다 먼저 조회함
    @Transient
    private boolean stored;

    protected OperatorSession() {
    }

    OperatorSession(OperatorAccount account, byte[] refreshTokenHash, Instant now) {
        this.id = UUID.randomUUID();
        this.operatorId = account.getId();
        this.refreshTokenHash = refreshTokenHash;
        this.sessionEpoch = account.getSessionEpoch();
        this.createdAt = now;
        this.lastUsedAt = now;
        this.expiresAt = now.plus(MAX_AGE);
    }

    LoginStage stageOf(OperatorAccount account) {
        if (account.isOtpEnrolled() && !otpVerified) {
            return LoginStage.OTP_REQUIRED;
        }
        if (account.isPasswordChangeRequired()) {
            return LoginStage.PASSWORD_CHANGE_REQUIRED;
        }
        return account.isOtpEnrolled() ? LoginStage.ACTIVE : LoginStage.OTP_ENROLLMENT_REQUIRED;
    }

    // 유효 조건은 002 data-model 2장
    boolean isValid(OperatorAccount account, Instant now) {
        return account.isActive()
                && account.getSessionEpoch() == sessionEpoch
                && now.isBefore(expiresAt)
                && now.isBefore(lastUsedAt.plus(IDLE_TIMEOUT))
                && (stageOf(account) != LoginStage.OTP_REQUIRED || now.isBefore(createdAt.plus(OTP_TIMEOUT)));
    }

    void verifyOtp() {
        this.otpVerified = true;
        this.pendingOtpSecret = null;
    }

    void startOtpEnrollment(byte[] encryptedSecret) {
        this.pendingOtpSecret = encryptedSecret;
    }

    /** 비밀번호를 바꾼 뒤에도 이 로그인을 유지 */
    void keepAfterPasswordChange(OperatorAccount account) {
        this.sessionEpoch = account.getSessionEpoch();
    }

    @PostLoad
    @PostPersist
    void markStored() {
        this.stored = true;
    }

    @Override
    public boolean isNew() {
        return !stored;
    }

    @Override
    public UUID getId() {
        return id;
    }

    public long getOperatorId() {
        return operatorId;
    }

    byte[] getPendingOtpSecret() {
        return pendingOtpSecret;
    }

    Instant getLastUsedAt() {
        return lastUsedAt;
    }
}
