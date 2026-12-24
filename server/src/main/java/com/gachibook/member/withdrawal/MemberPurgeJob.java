package com.gachibook.member.withdrawal;

import com.gachibook.common.login.LoginFailureLimiter;
import com.gachibook.member.account.MemberRepository;
import com.gachibook.member.auth.MemberSessionService;
import com.gachibook.member.passwordreset.PasswordResetRepository;
import com.gachibook.member.signup.EmailVerificationRepository;
import com.gachibook.member.signup.MailSendLimiter;
import java.time.Clock;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 삭제 예정 시각이 지난 회원과 기한이 지난 기록의 정리 (004 FR-004, research R9) */
@Component
public class MemberPurgeJob {

    private static final Logger log = LoggerFactory.getLogger(MemberPurgeJob.class);

    private final MemberPurgeService purges;
    private final MemberRepository members;
    private final EmailVerificationRepository verifications;
    private final PasswordResetRepository resets;
    private final MailSendLimiter mailLimiter;
    private final MemberSessionService sessions;
    private final LoginFailureLimiter loginLimiter;
    private final Clock clock;

    public MemberPurgeJob(MemberPurgeService purges, MemberRepository members,
            EmailVerificationRepository verifications, PasswordResetRepository resets, MailSendLimiter mailLimiter,
            MemberSessionService sessions, LoginFailureLimiter loginLimiter, Clock clock) {
        this.purges = purges;
        this.members = members;
        this.verifications = verifications;
        this.resets = resets;
        this.mailLimiter = mailLimiter;
        this.sessions = sessions;
        this.loginLimiter = loginLimiter;
        this.clock = clock;
    }

    /** 한 번 정리. 하나가 실패해도 나머지는 계속하고, 실패한 것은 다음 번에 다시 한다 */
    // 서버가 멈춰 잠금이 남아도 30분 뒤에는 다시 돎. 최소 시간은 서버마다 시계가 조금 달라도 한 번만 돌게 함
    @Scheduled(cron = "0 */10 * * * *")
    @SchedulerLock(name = "member-purge", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void run() {
        for (long memberId : members.findDueIds(clock.instant())) {
            attempt("회원 " + memberId + " 개인정보 삭제", () -> purges.purge(memberId));
        }
        attempt("인증 코드 정리", () -> verifications.deleteExpired(clock.instant()));
        attempt("재설정 링크 정리", () -> resets.deleteExpired(clock.instant()));
        attempt("발송 제한 기록 정리", mailLimiter::deleteOld);
        attempt("로그인 기록 정리", sessions::deleteEnded);
        attempt("연속 실패 기록 정리", loginLimiter::deleteOld);
    }

    private static void attempt(String name, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException e) {
            // DB 오류의 문장에는 개인정보가 들어 있을 수 있어 종류만 남김 (012 FR-005)
            log.error("{} 실패: {}", name, e.getClass().getName());
        }
    }
}
