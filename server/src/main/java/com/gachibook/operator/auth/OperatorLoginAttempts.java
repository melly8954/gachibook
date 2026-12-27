package com.gachibook.operator.auth;

import com.gachibook.audit.access.AccessRecorder;
import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.login.LoginRejectedException;
import com.gachibook.operator.auth.OperatorSessionService.StartedLogin;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 로그인 확인과 거절의 기록 (012 FR-003, research R10)
 *
 * <p>거절은 로그인 서비스의 트랜잭션이 끝난 뒤 따로 남긴다. 같은 트랜잭션에서 저장이 실패하면 연속 실패 횟수까지 되돌아가
 * 막힌 로그인이 풀린다.
 */
@Component
public class OperatorLoginAttempts {

    private final OperatorLoginService service;
    private final OperatorSessionService sessions;
    private final AccessRecorder access;
    private final TransactionTemplate transaction;

    public OperatorLoginAttempts(OperatorLoginService service, OperatorSessionService sessions, AccessRecorder access,
            TransactionTemplate transaction) {
        this.service = service;
        this.sessions = sessions;
        this.access = access;
        this.transaction = transaction;
    }

    /** 이메일과 비밀번호 확인 */
    StartedLogin login(String email, String password) {
        return recordingRejection(LoginEmail.normalize(email), () -> service.login(email, password));
    }

    /** 등록한 인증 앱의 코드 확인 */
    LoginStage verifyOtp(String refreshToken, String code) {
        return recordingRejection(emailOf(refreshToken), () -> service.verifyOtp(refreshToken, code));
    }

    /** 첫 코드로 OTP 등록을 마침 */
    LoginStage confirmOtpEnrollment(String refreshToken, String code) {
        return recordingRejection(emailOf(refreshToken), () -> service.confirmOtpEnrollment(refreshToken, code));
    }

    // 확인이 끝나면 로그인이 사라졌을 수 있어 먼저 읽음
    private String emailOf(String refreshToken) {
        return sessions.require(refreshToken).account().getEmail();
    }

    private <T> T recordingRejection(String email, Supplier<T> attempt) {
        try {
            return attempt.get();
        } catch (LoginRejectedException e) {
            transaction.executeWithoutResult(tx -> access.recordLoginFailure(email));
            throw e;
        }
    }
}
