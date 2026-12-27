package com.gachibook.notification.announcement;

import com.gachibook.common.persistence.RecordEntity;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.program.schedule.ScheduleStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import java.time.Duration;
import java.time.Instant;

/** 호스트가 일정의 손님에게 보낸 안내 (009 FR-007, data-model 6장). 만든 시각이 보낸 시각이다 */
@Entity
public class ScheduleAnnouncement extends RecordEntity {

    static final int CONTENT_MAX_LENGTH = 500;

    @Column(nullable = false, updatable = false)
    private long scheduleId;

    @Column(nullable = false, updatable = false)
    private long hostMemberId;

    @Column(length = CONTENT_MAX_LENGTH)
    private String content;

    @Column(nullable = false, updatable = false)
    private int recipientCount;

    protected ScheduleAnnouncement() {
    }

    ScheduleAnnouncement(long scheduleId, long hostMemberId, String content, int recipientCount) {
        this.scheduleId = scheduleId;
        this.hostMemberId = hostMemberId;
        this.content = content;
        this.recipientCount = recipientCount;
    }

    /** 안내를 보낼 수 있는 일정인지 여부. 취소되지 않았고 마지막 회차가 끝나지 않아야 한다 */
    public static boolean isOpen(ProgramSchedule schedule, Duration duration, Instant now) {
        return schedule.statusAt(now) != ScheduleStatus.CANCELLED
                && schedule.getLastStartAt().plus(duration).isAfter(now);
    }

    public long getScheduleId() {
        return scheduleId;
    }

    /** 보낸 글. 개인정보를 지워 비웠으면 null */
    public String getContent() {
        return content;
    }

    public int getRecipientCount() {
        return recipientCount;
    }
}
