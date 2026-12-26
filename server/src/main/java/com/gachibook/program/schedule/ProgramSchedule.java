package com.gachibook.program.schedule;

import com.gachibook.common.persistence.MutableEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.DynamicUpdate;

/** 일정 (006 data-model 3장). 예정과 종료는 저장하지 않고 시각으로 정한다 */
@Entity
@DynamicUpdate
public class ProgramSchedule extends MutableEntity {

    static final int REASON_MAX_LENGTH = 500;

    @Column(nullable = false, updatable = false)
    private long programId;

    @Column(nullable = false)
    private int capacity;

    // 이 목록만 바뀌어도 일정의 버전과 수정 시각이 오른다 (006 research R4)
    @ElementCollection
    @CollectionTable(name = "schedule_session", joinColumns = @JoinColumn(name = "schedule_id"))
    @OrderBy("sessionNo")
    private List<ScheduleSession> sessions = new ArrayList<>();

    @Column(nullable = false)
    private Instant firstStartAt;

    @Column(nullable = false)
    private Instant lastStartAt;

    private Instant cancelledAt;

    @Column(length = REASON_MAX_LENGTH)
    private String cancelReason;

    protected ProgramSchedule() {
    }

    /** @param startAts 시간 순서로 하나 이상 */
    public ProgramSchedule(long programId, int capacity, List<Instant> startAts) {
        this.programId = programId;
        this.capacity = capacity;
        writeSessions(startAts);
    }

    /** @param startAts 시간 순서로 하나 이상 */
    void change(int capacity, List<Instant> startAts) {
        this.capacity = capacity;
        if (!startAts.equals(getStartAts())) {
            writeSessions(startAts);
        }
    }

    void changeCapacity(int capacity) {
        this.capacity = capacity;
    }

    void cancel(String reason, Instant now) {
        this.cancelReason = reason;
        this.cancelledAt = now;
    }

    // 첫 회차와 마지막 회차의 시각이 회차와 어긋나지 않게 여기서만 적음 (006 research R4)
    private void writeSessions(List<Instant> startAts) {
        sessions.clear();
        for (int i = 0; i < startAts.size(); i++) {
            sessions.add(new ScheduleSession(i + 1, startAts.get(i)));
        }
        this.firstStartAt = startAts.getFirst();
        this.lastStartAt = startAts.getLast();
    }

    /** 예약이 완료되는 시각과 같이 마지막 회차가 시작되면 종료다 (006 research R5) */
    public ScheduleStatus statusAt(Instant now) {
        if (cancelledAt != null) {
            return ScheduleStatus.CANCELLED;
        }
        return lastStartAt.isAfter(now) ? ScheduleStatus.UPCOMING : ScheduleStatus.ENDED;
    }

    /** 첫 회차가 시작되었는지 여부. 취소된 일정도 시각으로만 정한다 */
    public boolean isStartedAt(Instant now) {
        return !firstStartAt.isAfter(now);
    }

    public long getProgramId() {
        return programId;
    }

    public int getCapacity() {
        return capacity;
    }

    public List<Instant> getStartAts() {
        return sessions.stream().map(ScheduleSession::getStartAt).toList();
    }

    public Instant getFirstStartAt() {
        return firstStartAt;
    }

    public Instant getLastStartAt() {
        return lastStartAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public String getCancelReason() {
        return cancelReason;
    }
}
