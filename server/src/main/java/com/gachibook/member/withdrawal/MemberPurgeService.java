package com.gachibook.member.withdrawal;

import com.gachibook.audit.purge.AuditEraser;
import com.gachibook.audit.purge.PurgeRecorder;
import com.gachibook.audit.purge.PurgedItem;
import com.gachibook.booking.core.BookingMemberCleanup;
import com.gachibook.common.login.LoginFailureLimiter;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.host.profile.HostMemberCleanup;
import com.gachibook.member.account.Member;
import com.gachibook.member.account.MemberRepository;
import com.gachibook.member.auth.MemberSessionService;
import com.gachibook.member.passwordreset.PasswordResetRepository;
import com.gachibook.notification.core.NotificationMemberCleanup;
import com.gachibook.program.ProgramHostEvents;
import com.gachibook.terms.TermsConsentService;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 탈퇴한 회원의 개인정보 삭제 (004 FR-004, data-model 7장) */
@Service
@Transactional
public class MemberPurgeService {

    private final MemberRepository members;
    private final MemberSessionService sessions;
    private final PasswordResetRepository resets;
    private final TermsConsentService consents;
    private final LoginFailureLimiter limiter;
    private final HostMemberCleanup hostCleanup;
    private final ProgramHostEvents programs;
    private final BookingMemberCleanup bookings;
    private final NotificationMemberCleanup notifications;
    private final AuditEraser audit;
    private final PurgeRecorder recorder;
    private final Clock clock;

    public MemberPurgeService(MemberRepository members, MemberSessionService sessions, PasswordResetRepository resets,
            TermsConsentService consents, LoginFailureLimiter limiter, HostMemberCleanup hostCleanup,
            ProgramHostEvents programs, BookingMemberCleanup bookings, NotificationMemberCleanup notifications,
            AuditEraser audit, PurgeRecorder recorder, Clock clock) {
        this.members = members;
        this.sessions = sessions;
        this.resets = resets;
        this.consents = consents;
        this.limiter = limiter;
        this.hostCleanup = hostCleanup;
        this.programs = programs;
        this.bookings = bookings;
        this.notifications = notifications;
        this.audit = audit;
        this.recorder = recorder;
        this.clock = clock;
    }

    /**
     * 회원 한 명의 개인정보 삭제. 그 사이에 철회했거나 이미 지웠으면 아무것도 하지 않는다
     *
     * <p>다른 spec이 회원의 개인정보를 저장하면 여기에 삭제와 파기 기록의 항목을 더한다(004 member-api 5장). 하나라도 실패하면 모두 되돌린다.
     * 이메일 인증과 발송 제한 기록은 새로 가입하려는 사람의 것일 수 있어 지우지 않는다(004 research R9).
     */
    public void purge(long memberId) {
        // 잠그기 전에 회원을 엔티티로 읽으면 잠근 뒤에도 옛 값이 보일 수 있어 이메일만 읽음
        Optional<String> email = members.findEmail(memberId);
        if (email.isEmpty()) {
            return;
        }
        // 잠그는 순서는 login_failure → member (004 research R9)
        limiter.clear(PrincipalType.MEMBER, email.get());
        Instant now = clock.instant();
        Optional<Member> due = members.findForUpdate(memberId)
                .filter(member -> !member.isActive() && !member.exists(now));
        if (due.isEmpty()) {
            return;
        }
        Set<PurgedItem> purged = EnumSet.noneOf(PurgedItem.class);
        if (sessions.endAll(memberId)) {
            purged.add(PurgedItem.SESSIONS);
        }
        resets.deleteByMemberId(memberId);
        if (consents.deleteAll(memberId)) {
            purged.add(PurgedItem.CONSENTS);
        }
        purged.addAll(hostCleanup.deleteAll(memberId));
        // 잠그는 순서는 program → program_schedule → booking_history → notification (008 research R2, 009 data-model 7장)
        purged.addAll(programs.deleteAll(memberId));
        purged.addAll(bookings.eraseReasons(memberId));
        purged.addAll(notifications.deleteAll(memberId));
        due.get().erase(now);
        // 같은 이메일로 이어서 가입할 수 있게 비운 이메일을 먼저 반영
        members.flush();
        // DB가 회원의 상태를 보고 허용하므로 지운 상태를 반영한 뒤에 비움 (012 data-model 6장)
        if (audit.erase(memberId)) {
            purged.add(PurgedItem.AUDIT_TEXTS);
        }
        recorder.record(memberId, purged);
    }

    /** 삭제 예정 시각이 지났지만 예약 작업이 아직 지우지 않은 회원을 먼저 삭제. 가입하는 트랜잭션에서 부른다 */
    public void purgeDue(String email) {
        members.findDueIdByEmail(email, clock.instant()).ifPresent(this::purge);
    }
}
