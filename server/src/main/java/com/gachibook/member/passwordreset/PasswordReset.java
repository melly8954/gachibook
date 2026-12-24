package com.gachibook.member.passwordreset;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.Duration;
import java.time.Instant;

/** 비밀번호 재설정 링크 (004 data-model 4장). 저장소의 쿼리로만 넣고 지운다 */
@Entity
public class PasswordReset {

    static final Duration LIFETIME = Duration.ofMinutes(30);

    @Id
    private Long memberId;

    @Column(nullable = false, unique = true)
    private byte[] tokenHash;

    @Column(nullable = false)
    private Instant expiresAt;

    protected PasswordReset() {
    }
}
