package com.gachibook.member.passwordreset;

import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.login.LoginFailureLimiter;
import com.gachibook.common.login.SecretTokens;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.member.account.Member;
import com.gachibook.member.account.MemberRepository;
import com.gachibook.member.auth.MemberSessionService;
import com.gachibook.member.signup.MailPurpose;
import com.gachibook.member.signup.MailSendLimiter;
import java.time.Clock;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 비밀번호 재설정 (004 FR-002, C-09, C-10) */
@Service
public class PasswordResetService {

    private final PasswordResetRepository resets;
    private final MemberRepository members;
    private final MemberSessionService sessions;
    private final MailSendLimiter mailLimiter;
    private final PasswordResetSender sender;
    private final LoginFailureLimiter loginLimiter;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public PasswordResetService(PasswordResetRepository resets, MemberRepository members,
            MemberSessionService sessions, MailSendLimiter mailLimiter, PasswordResetSender sender,
            LoginFailureLimiter loginLimiter, PasswordEncoder encoder, Clock clock) {
        this.resets = resets;
        this.members = members;
        this.sessions = sessions;
        this.mailLimiter = mailLimiter;
        this.sender = sender;
        this.loginLimiter = loginLimiter;
        this.encoder = encoder;
        this.clock = clock;
    }

    /**
     * 재설정 메일 요청
     *
     * <p>회원을 찾는 일부터 뒤에서 처리한다. 응답의 내용으로도 걸린 시간으로도 가입 여부가 드러나지 않는다(004 research R5).
     *
     * @return 다시 요청할 수 있을 때까지 남은 시간(초)
     */
    long request(String rawEmail) {
        String email = LoginEmail.normalize(rawEmail);
        long nextAfterSeconds = mailLimiter.reserve(MailPurpose.PASSWORD_RESET, email).nextAfterSeconds();
        sender.sendLater(email);
        return nextAfterSeconds;
    }

    /** 링크를 쓸 수 있는지 확인. 메일 검사 프로그램이 링크를 열어도 소모되지 않게 쓰지 않고 둔다 */
    @Transactional(readOnly = true)
    public void verify(String token) {
        resets.findMemberId(SecretTokens.hash(token), clock.instant())
                .flatMap(members::findById)
                .filter(member -> member.exists(clock.instant()))
                .orElseThrow(PasswordResetService::invalidLink);
    }

    /** 새 비밀번호 저장. 모든 기기를 로그아웃시키고 연속 실패 기록을 지운다. 탈퇴 유예 상태는 바꾸지 않는다 */
    @Transactional
    public void confirm(String token, String newPassword) {
        byte[] tokenHash = SecretTokens.hash(token);
        long memberId = resets.findMemberId(tokenHash, clock.instant())
                .orElseThrow(PasswordResetService::invalidLink);
        String email = members.findEmail(memberId).orElseThrow(PasswordResetService::invalidLink);
        // 잠그는 순서는 login_failure → member → password_reset (004 research R9)
        loginLimiter.clear(PrincipalType.MEMBER, email);
        Member member = members.findForUpdate(memberId).filter(found -> found.exists(clock.instant()))
                .orElseThrow(PasswordResetService::invalidLink);
        if (resets.use(tokenHash, clock.instant()) == 0) {
            throw invalidLink();
        }
        member.changePassword(encoder.encode(newPassword));
        sessions.endAll(memberId);
    }

    private static BusinessException invalidLink() {
        return new BusinessException(ErrorCode.PASSWORD_RESET_LINK_INVALID);
    }
}
