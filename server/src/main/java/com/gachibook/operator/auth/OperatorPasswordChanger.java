package com.gachibook.operator.auth;

import com.gachibook.common.login.LoginFailureLimiter;
import com.gachibook.common.login.LoginRejectedException;
import com.gachibook.common.login.PasswordPolicy;
import com.gachibook.common.login.PasswordVerifier;
import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.operator.account.OperatorAccount;
import java.util.List;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 본인의 비밀번호 변경. 로그인 단계와 내 계정(A-03)이 함께 쓴다 (002 research R8) */
@Service
@Transactional(noRollbackFor = LoginRejectedException.class)
public class OperatorPasswordChanger {

    private static final String CURRENT = "currentPassword";
    private static final String NEW = "newPassword";

    private final OperatorSessionService sessions;
    private final LoginFailureLimiter limiter;
    private final PasswordVerifier verifier;
    private final PasswordEncoder encoder;

    public OperatorPasswordChanger(OperatorSessionService sessions, LoginFailureLimiter limiter,
            PasswordVerifier verifier, PasswordEncoder encoder) {
        this.sessions = sessions;
        this.limiter = limiter;
        this.verifier = verifier;
        this.encoder = encoder;
    }

    /** 로그인을 마친 운영자의 비밀번호 변경. 지금 로그인만 남긴다 */
    public void changeMine(UUID sessionId, String currentPassword, String newPassword) {
        OperatorSessionService.Login login = sessions.requireActive(sessionId);
        change(login, currentPassword, newPassword, false);
        limiter.clear(PrincipalType.OPERATOR, login.account().getEmail());
    }

    /** @param temporary 임시 비밀번호를 바꾸는지 여부. 같은 값을 다시 넣으면 바꾼 것이 아니므로 거절한다 */
    void change(OperatorSessionService.Login login, String currentPassword, String newPassword, boolean temporary) {
        checkPolicy(newPassword);
        OperatorAccount account = login.account();
        limiter.begin(PrincipalType.OPERATOR, account.getEmail());
        if (!verifier.matches(currentPassword, account.getPasswordHash())) {
            limiter.recordFailure(PrincipalType.OPERATOR, account.getEmail());
            throw LoginRejectedException.invalidField(CURRENT, "현재 비밀번호가 맞지 않습니다. 다시 입력해 주십시오.");
        }
        if (temporary && newPassword.equals(currentPassword)) {
            throw invalidNew("임시 비밀번호와 다른 비밀번호를 입력해 주십시오.");
        }
        account.changePassword(encoder.encode(newPassword));
        login.session().keepAfterPasswordChange(account);
    }

    private static void checkPolicy(String password) {
        List<PasswordPolicy.Violation> violations = PasswordPolicy.check(password);
        if (violations.contains(PasswordPolicy.Violation.TOO_LONG)) {
            throw invalidNew("비밀번호가 너무 깁니다. 영문 기준 72자 이하로 입력해 주십시오.");
        }
        if (!violations.isEmpty()) {
            throw invalidNew("비밀번호는 8자 이상이며 영문, 숫자, 특수문자를 모두 포함해야 합니다.");
        }
    }

    private static BusinessException invalidNew(String message) {
        return BusinessException.invalidFields(List.of(new ApiError.FieldError(NEW, message)));
    }
}
