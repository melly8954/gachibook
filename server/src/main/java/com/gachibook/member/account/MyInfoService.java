package com.gachibook.member.account;

import com.gachibook.common.login.LoginFailureLimiter;
import com.gachibook.common.login.LoginRejectedException;
import com.gachibook.common.login.PasswordVerifier;
import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.member.auth.MemberSessionService;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회원 자신의 정보 조회와 수정 (004 FR-003, C-11) */
@Service
public class MyInfoService {

    private final MemberRepository members;
    private final MemberSessionService sessions;
    private final PasswordVerifier passwords;
    private final PasswordEncoder encoder;
    private final LoginFailureLimiter limiter;

    public MyInfoService(MemberRepository members, MemberSessionService sessions, PasswordVerifier passwords,
            PasswordEncoder encoder, LoginFailureLimiter limiter) {
        this.members = members;
        this.sessions = sessions;
        this.passwords = passwords;
        this.encoder = encoder;
        this.limiter = limiter;
    }

    @Transactional(readOnly = true)
    public Member get(long memberId) {
        return requireActive(members.findById(memberId));
    }

    /** 이름과 연락처 수정 */
    @Transactional
    public Member update(long memberId, String name, String phone, long version) {
        Member member = requireActive(members.findById(memberId));
        VersionCheck.requireSame(member, version);
        member.update(name, phone);
        return members.saveAndFlush(member);
    }

    /**
     * 비밀번호 변경. 지금 로그인만 남기고 다른 기기는 로그아웃시킨다
     *
     * <p>틀린 현재 비밀번호는 로그인 실패와 함께 세며, 거절해도 횟수는 저장한다(004 research R7).
     */
    @Transactional(noRollbackFor = LoginRejectedException.class)
    public Member changePassword(long memberId, UUID sessionId, String currentPassword, String newPassword) {
        // 잠그기 전에 회원을 엔티티로 읽으면 잠근 뒤에도 옛 값이 보일 수 있어 이메일만 읽음
        String email = members.findEmail(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
        limiter.begin(PrincipalType.MEMBER, email);
        Member member = requireActive(members.findForUpdate(memberId));
        if (!passwords.matches(currentPassword, member.getPasswordHash())) {
            limiter.recordFailure(PrincipalType.MEMBER, email);
            throw LoginRejectedException.invalidField("currentPassword", "현재 비밀번호가 맞지 않아요.");
        }
        member.changePassword(encoder.encode(newPassword));
        members.saveAndFlush(member);
        sessions.keepOnly(sessionId, member);
        limiter.clear(PrincipalType.MEMBER, email);
        return member;
    }

    private static Member requireActive(Optional<Member> member) {
        return member.filter(Member::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
    }
}
