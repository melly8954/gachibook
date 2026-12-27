package com.gachibook.notification.job;

import com.gachibook.common.time.ClockConfig;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** 시간에 맞춰 만들 알림의 대상 (009 research R10). 이미 만든 것은 뺀다 */
@Repository
class TimedNotificationTargets {

    /** 전날 안내를 받을 회차 */
    record Session(long bookingId, int sessionNo) {
    }

    private final JdbcClient jdbc;

    TimedNotificationTargets(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** 확정된 예약의 회차 가운데 그날(KST) 시작하는 것 */
    List<Session> findSessionsOn(LocalDate day) {
        return jdbc.sql("""
                select b.id as booking_id, ss.session_no from booking b
                  join schedule_session ss on ss.schedule_id = b.schedule_id
                 where b.status = 'CONFIRMED' and ss.start_at >= :from and ss.start_at < :to
                   and not exists (select 1 from notification n
                                    where n.dedupe_key = 'SESSION_REMINDER:' || b.id || ':' || ss.session_no)
                 order by b.id, ss.session_no""")
                .param("from", startOf(day)).param("to", startOf(day.plusDays(1))).query(Session.class).list();
    }

    /** 자동 거절까지 24시간 이내인 신청. 신청할 때 이미 그랬으면 새 예약 알림에 기한이 있으므로 뺀다 */
    List<Long> findDueSoon(Instant now) {
        return jdbc.sql("""
                select b.id from booking b
                 where b.status = 'REQUESTED' and b.reject_due_at > :now
                   and b.reject_due_at <= cast(:now as timestamptz) + interval '24 hours'
                   and b.reject_due_at > b.requested_at + interval '24 hours'
                   and not exists (select 1 from notification n where n.dedupe_key = 'BOOKING_DUE_SOON:' || b.id)
                 order by b.id""").param("now", Timestamp.from(now)).query(Long.class).list();
    }

    private static Timestamp startOf(LocalDate day) {
        return Timestamp.from(day.atStartOfDay(ClockConfig.KST).toInstant());
    }
}
