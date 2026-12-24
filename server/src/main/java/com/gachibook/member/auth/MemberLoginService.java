package com.gachibook.member.auth;

import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.login.LoginFailureLimiter;
import com.gachibook.common.login.LoginRejectedException;
import com.gachibook.common.login.PasswordVerifier;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.member.account.Member;
import com.gachibook.member.account.MemberRepository;
import com.gachibook.member.auth.MemberSessionService.Login;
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

    public MemberLoginService(MemberRepository members, MemberSessionService sessions, PasswordVerifier passwords,
            LoginFailureLimiter limiter) {
        this.members = members;
        this.sessions = sessions;
        this.passwords = passwords;
        this.limiter = limiter;
    }

    /** @param previousToken 같은 브라우저에 남아 있던 갱신 토큰. 없으면 null */
    Login login(String rawEmail, String password, SessionKind kind, String previousToken) {
        String email = LoginEmail.normalize(rawEmail);
        limiter.begin(PrincipalType.MEMBER, email);
        // TODO: 비밀번호가 맞는 탈퇴 유예 회원에게는 철회 안내 (004 T045)
        Optional<Member> member = members.findByEmail(email).filter(Member::isActive);
        // 이메일이 없는지 비밀번호가 틀린지 밝히지 않음 (C-07)
        if (!passwords.matches(password, member.map(Member::getPasswordHash).orElse(null))) {
            limiter.recordFailure(PrincipalType.MEMBER, email);
            throw new LoginRejectedException(ErrorCode.LOGIN_FAILED);
        }
        limiter.clear(PrincipalType.MEMBER, email);
        return sessions.start(member.orElseThrow(), kind, previousToken);
    }
}
