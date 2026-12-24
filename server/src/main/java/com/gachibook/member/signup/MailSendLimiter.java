package com.gachibook.member.signup;

import com.gachibook.common.login.LoginRejectedException.RetryAfter;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 메일 발송 제한 (004 research R6)
 *
 * <p>메일을 보내기 전에 {@link #reserve}로 횟수를 먼저 쓰고, 보내지 못하면 {@link #release}로 되돌린다.
 */
@Component
@Transactional
public class MailSendLimiter {

    private static final Duration INTERVAL = Duration.ofSeconds(60);
    private static final Duration WINDOW = Duration.ofHours(1);
    private static final int MAX_PER_WINDOW = 5;

    private record Sent(OffsetDateTime windowStartedAt, int sentCount, OffsetDateTime lastSentAt) {

        Instant nextAllowedAt() {
            if (lastSentAt == null) {
                return Instant.MIN;
            }
            Instant afterInterval = lastSentAt.toInstant().plus(INTERVAL);
            Instant afterWindow = windowStartedAt.toInstant().plus(WINDOW);
            return sentCount >= MAX_PER_WINDOW && afterWindow.isAfter(afterInterval) ? afterWindow : afterInterval;
        }
    }

    /**
     * 메일 한 통을 보내도 된다는 허락
     *
     * @param nextAfterSeconds 다음 메일을 요청할 수 있을 때까지 남은 시간
     */
    public static final class Reservation {

        private final MailPurpose purpose;
        private final String email;
        private final Sent before;
        private final Sent after;
        private final long nextAfterSeconds;

        private Reservation(MailPurpose purpose, String email, Sent before, Sent after, long nextAfterSeconds) {
            this.purpose = purpose;
            this.email = email;
            this.before = before;
            this.after = after;
            this.nextAfterSeconds = nextAfterSeconds;
        }

        public long nextAfterSeconds() {
            return nextAfterSeconds;
        }
    }

    private final JdbcClient jdbc;
    private final Clock clock;

    public MailSendLimiter(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** 발송 횟수 쓰기. 너무 잦으면 MAIL_SEND_LIMITED 예외를 던진다. 없는 계정의 이메일도 똑같이 센다 */
    public Reservation reserve(MailPurpose purpose, String email) {
        // 행을 만들고 따로 잠그면 그 사이에 정리 작업이 지울 수 있어 한 문장으로 만들거나 잠금
        Sent before = jdbc.sql("""
                insert into mail_send_limit (purpose, email, window_started_at, sent_count)
                values (:purpose, :email, :now, 0)
                on conflict (purpose, email) do update set sent_count = mail_send_limit.sent_count
                returning window_started_at, sent_count, last_sent_at""")
                .param("purpose", purpose.name()).param("email", email).param("now", now())
                .query(Sent.class).single();
        // 다른 요청을 기다린 뒤의 시각으로 판단
        OffsetDateTime now = now();
        if (now.toInstant().isBefore(before.nextAllowedAt())) {
            throw new BusinessException(ErrorCode.MAIL_SEND_LIMITED, null,
                    new RetryAfter(secondsUntil(before, now)));
        }
        boolean newWindow = !now.isBefore(before.windowStartedAt().plus(WINDOW));
        Sent after = new Sent(newWindow ? now : before.windowStartedAt(), newWindow ? 1 : before.sentCount() + 1, now);
        save(purpose, email, after, before.lastSentAt());
        return new Reservation(purpose, email, before, after, secondsUntil(after, now));
    }

    /** 보내지 못한 메일의 횟수와 시각을 보내기 전으로 되돌리기 */
    public void release(Reservation reservation) {
        save(reservation.purpose, reservation.email, reservation.before, reservation.after.lastSentAt());
    }

    /** 더는 제한에 쓰지 않는 기록 정리. 다른 요청이 쓰는 행은 건너뛴다 (004 research R9) */
    public void deleteOld() {
        OffsetDateTime now = now();
        jdbc.sql("""
                delete from mail_send_limit where (purpose, email) in (
                    select purpose, email from mail_send_limit
                     where window_started_at <= :window and (last_sent_at is null or last_sent_at <= :interval)
                       for update skip locked)""")
                .param("window", now.minus(WINDOW)).param("interval", now.minus(INTERVAL)).update();
    }

    // 그 사이에 다른 요청이 새로 보냈으면 그 기록을 덮지 않음
    private void save(MailPurpose purpose, String email, Sent sent, OffsetDateTime expectedLastSentAt) {
        jdbc.sql("""
                update mail_send_limit
                   set window_started_at = :window, sent_count = :count, last_sent_at = cast(:last as timestamptz)
                 where purpose = :purpose and email = :email
                   and last_sent_at is not distinct from cast(:expected as timestamptz)""")
                .param("window", sent.windowStartedAt()).param("count", sent.sentCount())
                .param("last", sent.lastSentAt()).param("expected", expectedLastSentAt)
                .param("purpose", purpose.name()).param("email", email).update();
    }

    private static long secondsUntil(Sent sent, OffsetDateTime now) {
        return Duration.between(now.toInstant(), sent.nextAllowedAt()).plusSeconds(1).minusNanos(1).toSeconds();
    }

    // DB가 저장하는 자릿수에 맞춰야 release에서 같은 시각인지 비교할 수 있음
    private OffsetDateTime now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS).atOffset(ZoneOffset.UTC);
    }
}
