package com.gachibook.notification.announcement;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingLock;
import com.gachibook.booking.core.BookingLock.Target;
import com.gachibook.booking.core.BookingPresence;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.time.ClockConfig;
import com.gachibook.notification.core.BookingNotifications;
import com.gachibook.program.Program;
import com.gachibook.program.ProgramLock;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.program.schedule.ProgramScheduleRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 일정의 손님에게 안내 보내기 (009 FR-007, research R12). 활동 정지 중에도 보낼 수 있다 */
@Service
@Transactional
public class ScheduleAnnouncementService {

    // 009 FR-007: 한 일정에 하루 3번까지
    private static final int DAILY_LIMIT = 3;

    private final ScheduleAnnouncementRepository announcements;
    private final ProgramScheduleRepository schedules;
    private final ProgramLock programLock;
    private final BookingLock bookingLock;
    private final BookingPresence bookings;
    private final BookingNotifications notifications;
    private final Clock clock;

    public ScheduleAnnouncementService(ScheduleAnnouncementRepository announcements,
            ProgramScheduleRepository schedules, ProgramLock programLock, BookingLock bookingLock,
            BookingPresence bookings, BookingNotifications notifications, Clock clock) {
        this.announcements = announcements;
        this.schedules = schedules;
        this.programLock = programLock;
        this.bookingLock = bookingLock;
        this.bookings = bookings;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** 보낸 안내와 지금 보낼 수 있는지의 조회 */
    @Transactional(readOnly = true)
    public ScheduleAnnouncements find(long memberId, long programId, long scheduleId) {
        Program program = programLock.findOwned(memberId, programId);
        ProgramSchedule schedule = schedules.findByIdAndProgramId(scheduleId, programId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        return viewOf(program, schedule, (int) bookings.countOf(scheduleId).activeCount(), clock.instant());
    }

    /** 활성 예약을 가진 손님 모두에게 보내기. 안내와 손님마다의 알림을 함께 저장한다 */
    public ScheduleAnnouncements send(long memberId, long programId, long scheduleId, String content) {
        Target target = bookingLock.lockForAnnouncement(memberId, programId, scheduleId);
        List<Booking> recipients = bookingLock.lockActive(scheduleId);
        Instant now = clock.instant();
        requireSendable(target, recipients, now);
        ScheduleAnnouncement sent = announcements.saveAndFlush(
                new ScheduleAnnouncement(scheduleId, memberId, content.strip(), recipients.size()));
        recipients.forEach(booking -> notifications.announced(booking, sent.getId(), sent.getContent()));
        return viewOf(target.program(), target.schedule(), recipients.size(), now);
    }

    // 여러 조건에 걸리면 먼저 걸린 것을 답함 (009 notification-api 6장)
    private void requireSendable(Target target, List<Booking> recipients, Instant now) {
        if (!isOpen(target.program(), target.schedule(), now)) {
            throw new BusinessException(ErrorCode.ANNOUNCEMENT_SCHEDULE_CLOSED);
        }
        if (remainingToday(target.schedule().getId(), now) == 0) {
            throw new BusinessException(ErrorCode.ANNOUNCEMENT_LIMIT_EXCEEDED);
        }
        if (recipients.isEmpty()) {
            throw new BusinessException(ErrorCode.ANNOUNCEMENT_NO_RECIPIENT);
        }
    }

    private ScheduleAnnouncements viewOf(Program program, ProgramSchedule schedule, int recipientCount, Instant now) {
        int remaining = remainingToday(schedule.getId(), now);
        return new ScheduleAnnouncements(
                announcements.findByScheduleIdOrderByIdDesc(schedule.getId()).stream()
                        .map(ScheduleAnnouncements.Item::from).toList(),
                recipientCount, remaining,
                isOpen(program, schedule, now) && remaining > 0 && recipientCount > 0);
    }

    private static boolean isOpen(Program program, ProgramSchedule schedule, Instant now) {
        return ScheduleAnnouncement.isOpen(schedule,
                Duration.ofMinutes(program.getContent().getDurationMinutes()), now);
    }

    private int remainingToday(long scheduleId, Instant now) {
        Instant today = now.atZone(ClockConfig.KST).toLocalDate().atStartOfDay(ClockConfig.KST).toInstant();
        long sent = announcements.countByScheduleIdAndCreatedAtGreaterThanEqual(scheduleId, today);
        return (int) Math.max(0, DAILY_LIMIT - sent);
    }
}
