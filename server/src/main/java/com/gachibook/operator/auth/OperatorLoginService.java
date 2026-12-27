package com.gachibook.operator.auth;

import com.gachibook.audit.access.AccessRecorder;
import com.gachibook.common.login.LocalFixedCode;
import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.login.LoginFailureLimiter;
import com.gachibook.common.login.LoginRejectedException;
import com.gachibook.common.login.PasswordVerifier;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.operator.account.OperatorAccount;
import com.gachibook.operator.account.OperatorAccountRepository;
import com.gachibook.operator.auth.OperatorSessionService.Login;
import com.gachibook.operator.auth.OperatorSessionService.StartedLogin;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자 로그인 단계의 처리 (002 FR-004, FR-005, research R2)
 *
 * <p>거절해도 연속 실패 횟수는 저장한다. 성공은 같은 트랜잭션에서 기록하고, 거절은 이 트랜잭션이 끝난 뒤
 * {@link OperatorLoginAttempts}가 기록한다(012 research R10).
 */
@Service
@Transactional(noRollbackFor = LoginRejectedException.class)
public class OperatorLoginService {

    /** OTP 등록에 쓸 값. 화면에 한 번 보이고 로그에 남기지 않는다 */
    record OtpEnrollment(String otpauthUri, String manualKey) {
    }

    // 고정 코드로 등록해도 이어서 인증 앱의 코드를 쓸 수 있게 가장 앞 칸으로 적음
    private static final long FIXED_CODE_STEP = 0;

    private final OperatorAccountRepository accounts;
    private final OperatorSessionService sessions;
    private final OperatorPasswordChanger passwordChanger;
    private final PasswordVerifier passwords;
    private final LoginFailureLimiter limiter;
    private final TotpService totp;
    private final OtpSecretCipher cipher;
    private final LocalFixedCode fixedCode;
    private final AccessRecorder access;
    private final Clock clock;

    public OperatorLoginService(OperatorAccountRepository accounts, OperatorSessionService sessions,
            OperatorPasswordChanger passwordChanger, PasswordVerifier passwords, LoginFailureLimiter limiter,
            TotpService totp, OtpSecretCipher cipher, LocalFixedCode fixedCode, AccessRecorder access,
            Clock clock) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.passwordChanger = passwordChanger;
        this.passwords = passwords;
        this.limiter = limiter;
        this.totp = totp;
        this.cipher = cipher;
        this.fixedCode = fixedCode;
        this.access = access;
        this.clock = clock;
    }

    /** 이메일과 비밀번호 확인 */
    StartedLogin login(String rawEmail, String password) {
        String email = LoginEmail.normalize(rawEmail);
        limiter.begin(PrincipalType.OPERATOR, email);
        Optional<OperatorAccount> found = accounts.findByEmail(email);
        if (!passwords.matches(password, found.map(OperatorAccount::getPasswordHash).orElse(null))) {
            throw failed(email, ErrorCode.LOGIN_FAILED);
        }
        OperatorAccount account = found.orElseThrow();
        // 비활성과 기한 만료는 비밀번호를 아는 사람에게만 알리고, 추측이 아니므로 실패로 세지 않음 (operator-api 4장)
        if (!account.isActive()) {
            throw new LoginRejectedException(ErrorCode.OPERATOR_INACTIVE);
        }
        if (account.isTempPasswordExpired(clock.instant())) {
            throw new LoginRejectedException(ErrorCode.OPERATOR_TEMP_PASSWORD_EXPIRED);
        }
        return sessions.start(account);
    }

    /** 등록한 인증 앱의 코드 확인 */
    LoginStage verifyOtp(String refreshToken, String code) {
        Login login = sessions.require(refreshToken, LoginStage.OTP_REQUIRED);
        OperatorAccount account = login.account();
        limiter.begin(PrincipalType.OPERATOR, account.getEmail());
        boolean verified = fixedCode.matches(code) || totp
                .findStep(cipher.decrypt(account.getOtpSecret()), code, clock.instant(), account.getOtpLastUsedStep())
                .filter(step -> accounts.useOtpStep(account.getId(), account.getSessionEpoch(), step) == 1)
                .isPresent();
        if (!verified) {
            throw failed(account.getEmail(), ErrorCode.OPERATOR_OTP_INVALID);
        }
        login.session().verifyOtp();
        return finishStep(login);
    }

    /** 임시 비밀번호를 본인의 비밀번호로 변경 */
    LoginStage changePassword(String refreshToken, String currentPassword, String newPassword) {
        Login login = sessions.require(refreshToken, LoginStage.PASSWORD_CHANGE_REQUIRED);
        passwordChanger.change(login, currentPassword, newPassword, true);
        return finishStep(login);
    }

    /** OTP 등록 시작. 부를 때마다 새 값으로 바뀐다 */
    OtpEnrollment startOtpEnrollment(String refreshToken) {
        Login login = sessions.require(refreshToken, LoginStage.OTP_ENROLLMENT_REQUIRED);
        byte[] secret = totp.newSecret();
        login.session().startOtpEnrollment(cipher.encrypt(secret));
        return new OtpEnrollment(totp.otpauthUri(login.account().getEmail(), secret), totp.manualKey(secret));
    }

    /** 첫 코드를 확인해 OTP 등록을 마침. 비밀 값을 보고 있는 사람의 입력이라 실패로 세지 않는다 (002 research R6) */
    LoginStage confirmOtpEnrollment(String refreshToken, String code) {
        Login login = sessions.require(refreshToken, LoginStage.OTP_ENROLLMENT_REQUIRED);
        byte[] pending = login.session().getPendingOtpSecret();
        long step = Optional.ofNullable(pending)
                .flatMap(secret -> fixedCode.matches(code) ? Optional.of(FIXED_CODE_STEP)
                        : totp.findStep(cipher.decrypt(secret), code, clock.instant(), null))
                .orElseThrow(() -> new LoginRejectedException(ErrorCode.OPERATOR_OTP_INVALID));
        login.account().enrollOtp(pending, step);
        login.session().verifyOtp();
        return finishStep(login);
    }

    private LoginStage finishStep(Login login) {
        LoginStage stage = login.stage();
        if (stage == LoginStage.ACTIVE) {
            limiter.clear(PrincipalType.OPERATOR, login.account().getEmail());
            accounts.recordLogin(login.account().getId(), clock.instant());
            access.recordLogin(login.account());
        }
        return stage;
    }

    private LoginRejectedException failed(String email, ErrorCode code) {
        limiter.recordFailure(PrincipalType.OPERATOR, email);
        return new LoginRejectedException(code);
    }
}
