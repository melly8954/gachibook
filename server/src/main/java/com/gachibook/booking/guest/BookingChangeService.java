package com.gachibook.booking.guest;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingDeadlines;
import com.gachibook.booking.core.BookingHistoryRepository;
import com.gachibook.booking.core.BookingLock;
import com.gachibook.notification.core.BookingNotifications;
import com.gachibook.program.schedule.ProgramScheduleRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 손님의 취소와 인원 줄이기 (008 FR-006, FR-015). 자리는 커밋과 함께 풀린다 (008 FR-009) */
@Service
@Transactional
public class BookingChangeService {

    private final BookingLock lock;
    private final BookingHistoryRepository histories;
    private final ProgramScheduleRepository schedules;
    private final BookingNotifications notifications;
    private final Clock clock;

    public BookingChangeService(BookingLock lock, BookingHistoryRepository histories,
            ProgramScheduleRepository schedules, BookingNotifications notifications, Clock clock) {
        this.lock = lock;
        this.histories = histories;
        this.schedules = schedules;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** 예약 취소 */
    public void cancel(long memberId, long id, BookingCancelForm form) {
        String reasonText = form.checkedText();
        Booking booking = lock.lockOwned(memberId, id);
        histories.save(booking.cancelByGuest(form.reasonCode(), reasonText, deadlinesOf(booking), clock.instant()));
        notifications.cancelledByGuest(booking, form.reasonCode(), reasonText);
    }

    /** 인원 줄이기 */
    public void reducePeople(long memberId, long id, BookingPeopleForm form) {
        Booking booking = lock.lockOwned(memberId, id);
        int before = booking.getPeople();
        histories.save(booking.reducePeople(form.people(), form.version(), deadlinesOf(booking), clock.instant()));
        notifications.peopleReduced(booking, before);
    }

    private BookingDeadlines deadlinesOf(Booking booking) {
        return BookingDeadlines.of(schedules.findById(booking.getScheduleId()).orElseThrow());
    }
}
