package com.gachibook.member.auth;

import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.login.LoginFailureLimiter;
import com.gachibook.common.login.LoginRejectedException;
import com.gachibook.common.login.PasswordVerifier;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.member.account.Member;
import com.gachibook.member.account.MemberRepository;
import com.gachibook.member.account.WithdrawalSchedule;
import com.gachibook.member.auth.MemberSessionService.Login;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 이메일과 비밀번호 로그인 (004 FR-001, C-07). 거절해도 연속 실패 횟수는 저장한다 */
@Service
@Transactional(noRollbackFor = LoginRejectedException.class)
public class MemberLoginService {

    private final MemberRepository members;
    private final MemberSessionService sessions;
    private final PasswordVerifier passwords;
    private final LoginFailureLimiter limiter;
    private final Clock clock;

    public MemberLoginService(MemberRepository members, MemberSessionService sessions, PasswordVerifier passwords,
            LoginFailureLimiter limiter, Clock clock) {
        this.members = members;
        this.sessions = sessions;
        this.passwords = passwords;
        this.limiter = limiter;
        this.clock = clock;
    }

    /** @param previousToken 같은 브라우저에 남아 있던 갱신 토큰. 없으면 null */
    Login login(String rawEmail, String password, SessionKind kind, String previousToken) {
        String email = LoginEmail.normalize(rawEmail);
        limiter.begin(PrincipalType.MEMBER, email);
        Optional<Member> member = members.findByEmail(email)
                .filter(found -> found.isActive() || found.exists(clock.instant()));
        // 이메일이 없는지 비밀번호가 틀린지 밝히지 않음 (C-07)
        if (!passwords.matches(password, member.map(Member::getPasswordHash).orElse(null))) {
            limiter.recordFailure(PrincipalType.MEMBER, email);
            throw new LoginRejectedException(ErrorCode.LOGIN_FAILED);
        }
        Member verified = member.orElseThrow();
        if (!verified.isActive()) {
            // 비밀번호를 아는 사람에게만 알림. 되돌려도 되는 예외라 연속 실패 횟수는 바뀌지 않는다 (004 research R7, R8)
            throw new BusinessException(ErrorCode.MEMBER_WITHDRAWAL_PENDING, null,
                    new WithdrawalSchedule(verified.getDeletionScheduledAt()));
        }
        limiter.clear(PrincipalType.MEMBER, email);
        return sessions.start(verified, kind, previousToken);
    }
}
