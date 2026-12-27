package com.gachibook.member.withdrawal;

import com.gachibook.booking.core.BookingPresence;
import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.login.LoginFailureLimiter;
import com.gachibook.common.login.LoginRejectedException;
import com.gachibook.common.login.PasswordVerifier;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.host.profile.HostMemberCleanup;
import com.gachibook.member.account.Member;
import com.gachibook.member.account.MemberRepository;
import com.gachibook.member.auth.MemberSessionService.Login;
import com.gachibook.member.auth.MemberSessionService;
import com.gachibook.member.auth.SessionKind;
import com.gachibook.program.ProgramHostEvents;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 탈퇴와 철회 (004 FR-004, research R8) */
@Service
public class WithdrawalService {

    /** 탈퇴할 수 없는 이유 (004 member-api 4장) */
    enum Blocker {
        /** 손님으로 한 활성 예약이 있음 */
        ACTIVE_BOOKING,
        /** 공개한 프로그램이 있음 */
        PUBLIC_PROGRAM,
        /** 호스트로 받은 활성 예약이 있음 */
        HOST_ACTIVE_BOOKING
    }

    private final MemberRepository members;
    private final MemberSessionService sessions;
    private final PasswordVerifier passwords;
    private final LoginFailureLimiter limiter;
    private final HostMemberCleanup hostCleanup;
    private final ProgramHostEvents programs;
    private final BookingPresence bookings;
    private final Clock clock;

    public WithdrawalService(MemberRepository members, MemberSessionService sessions, PasswordVerifier passwords,
            LoginFailureLimiter limiter, HostMemberCleanup hostCleanup, ProgramHostEvents programs,
            BookingPresence bookings, Clock clock) {
        this.members = members;
        this.sessions = sessions;
        this.passwords = passwords;
        this.limiter = limiter;
        this.hostCleanup = hostCleanup;
        this.programs = programs;
        this.bookings = bookings;
        this.clock = clock;
    }

    /** 지금 탈퇴하면 정해질 삭제 예정 시각 */
    Instant deletionTimeIfWithdrawnNow() {
        return Member.deletionTimeFor(clock.instant());
    }

    /**
     * 탈퇴. 모든 기기를 로그아웃시키고 7일 뒤에 개인정보를 지운다. 심사 중인 호스트 요청은 취소한다
     *
     * <p>거절 조건은 회원 행을 잠근 뒤에 확인해야 같은 때 생긴 예약이나 공개를 놓치지 않는다.
     *
     * @return 삭제 예정 시각
     */
    @Transactional
    public Instant withdraw(long memberId) {
        Member member = members.findForUpdate(memberId).filter(Member::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
        List<Blocker> blockers = findBlockers(memberId);
        if (!blockers.isEmpty()) {
            throw new BusinessException(ErrorCode.MEMBER_WITHDRAWAL_BLOCKED, null, Map.of("reasons", blockers));
        }
        hostCleanup.cancelPendingReview(memberId);
        member.withdraw(clock.instant());
        sessions.endAll(memberId);
        return member.getDeletionScheduledAt();
    }

    private List<Blocker> findBlockers(long memberId) {
        List<Blocker> blockers = new ArrayList<>();
        if (bookings.hasActiveAsGuest(memberId)) {
            blockers.add(Blocker.ACTIVE_BOOKING);
        }
        if (programs.hasPublic(memberId)) {
            blockers.add(Blocker.PUBLIC_PROGRAM);
        }
        if (bookings.hasActiveAsHost(memberId)) {
            blockers.add(Blocker.HOST_ACTIVE_BOOKING);
        }
        return blockers;
    }

    /**
     * 비밀번호를 확인하고 탈퇴를 철회한 뒤 로그인
     *
     * <p>탈퇴 유예가 아닌 계정이면 로그인과 같다. 다른 기기에서 먼저 철회한 경우다. 거절해도 연속 실패 횟수는 저장한다.
     *
     * @param previousToken 같은 브라우저에 남아 있던 갱신 토큰. 없으면 null
     */
    @Transactional(noRollbackFor = LoginRejectedException.class)
    public Login cancel(String rawEmail, String password, SessionKind kind, String previousToken) {
        String email = LoginEmail.normalize(rawEmail);
        limiter.begin(PrincipalType.MEMBER, email);
        // 기다리는 동안 7일이 지났을 수 있어 잠근 뒤의 시각으로 판단
        Optional<Member> found = members.findByEmailForUpdate(email)
                .filter(member -> member.exists(clock.instant()));
        if (!passwords.matches(password, found.map(Member::getPasswordHash).orElse(null))) {
            limiter.recordFailure(PrincipalType.MEMBER, email);
            throw new LoginRejectedException(ErrorCode.LOGIN_FAILED);
        }
        limiter.clear(PrincipalType.MEMBER, email);
        Member member = found.orElseThrow();
        member.cancelWithdrawal();
        return sessions.start(member, kind, previousToken);
    }
}
