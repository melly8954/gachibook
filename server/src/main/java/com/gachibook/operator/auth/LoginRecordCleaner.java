package com.gachibook.operator.auth;

import com.gachibook.common.login.LoginFailureLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 지난 로그인 기록과 실패 기록의 정리. 로그인할 때마다 부른다 (002 research R10) */
@Component
public class LoginRecordCleaner {

    private static final Logger log = LoggerFactory.getLogger(LoginRecordCleaner.class);

    private final OperatorSessionService sessions;
    private final LoginFailureLimiter limiter;

    public LoginRecordCleaner(OperatorSessionService sessions, LoginFailureLimiter limiter) {
        this.sessions = sessions;
        this.limiter = limiter;
    }

    void clean() {
        try {
            sessions.deleteExpired();
            limiter.deleteOld();
        } catch (RuntimeException e) {
            // 남은 기록은 유효한지 따로 확인하므로 정리하지 못해도 로그인을 막지 않음
            log.warn("지난 로그인 기록을 정리하지 못함", e);
        }
    }
}
