package com.gachibook.member.auth;

import java.time.Duration;
import java.time.Instant;

/** 로그인 종류. 쓰지 않을 때 로그인이 끝나는 기한이 다르다 (004 research R1, C-07) */
public enum SessionKind {

    WEB(Duration.ofHours(24)),
    WEB_REMEMBER(Duration.ofDays(14)),
    /** 로그아웃할 때까지 유지 */
    APP(null);

    private final Duration idleTimeout;

    SessionKind(Duration idleTimeout) {
        this.idleTimeout = idleTimeout;
    }

    boolean isExpired(Instant lastUsedAt, Instant now) {
        return idleTimeout != null && !now.isBefore(lastUsedAt.plus(idleTimeout));
    }

    Duration idleTimeout() {
        return idleTimeout;
    }
}
