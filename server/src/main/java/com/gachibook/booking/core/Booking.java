package com.gachibook.booking.core;

import com.gachibook.common.persistence.AlreadyProcessedException;
import com.gachibook.common.persistence.MutableEntity;
import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.program.ConfirmMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.hibernate.annotations.DynamicUpdate;

/**
 * 예약 (008 data-model 1장)
 *
 * <p>상태와 인원은 이 클래스의 메서드로만 바뀐다. 바꾸는 메서드는 상태, 기한 순서로 확인하고, 같은 트랜잭션에 저장할 이력을
 * 돌려준다(008 research R5).
 */
@Entity
@DynamicUpdate
public class Booking extends MutableEntity {

    @Column(nullable = false, updatable = false, length = 13)
    private String bookingNumber;

    @Column(nullable = false, updatable = false)
    private long memberId;

    @Column(nullable = false, updatable = false)
    private long scheduleId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status;

    @Column(nullable = false)
    private int people;

    @Column(nullable = false, updatable = false)
    private int initialPeople;

    @Column(nullable = false, updatable = false)
    private int unitPrice;

    @Column(nullable = false)
    private long estimatedAmount;

    @Column(nullable = false, updatable = false)
    private Instant requestedAt;

    // 호스트 승인 방식으로 신청한 예약에만 있음
    @Column(updatable = false)
    private Instant rejectDueAt;

    @Column(nullable = false)
    private Instant lastChangedAt;

    protected Booking() {
    }

    /** 새 신청. 확정 방식에 따라 확정됨이나 신청됨으로 시작한다 (008 FR-004) */
    public Booking(String bookingNumber, long memberId, long scheduleId, ConfirmMode confirmMode, int people,
            int unitPrice, BookingDeadlines deadlines, Instant now) {
        this.bookingNumber = bookingNumber;
        this.memberId = memberId;
        this.scheduleId = scheduleId;
        this.initialPeople = people;
        this.unitPrice = unitPrice;
        writePeople(people);
        this.requestedAt = now;
        this.lastChangedAt = now;
        if (confirmMode == ConfirmMode.AUTO) {
            this.status = BookingStatus.CONFIRMED;
        } else {
            this.status = BookingStatus.REQUESTED;
            this.rejectDueAt = deadlines.rejectDueAt(now);
        }
    }

    /** 신청의 이력. 예약을 저장한 뒤에 부른다 */
    public BookingHistory requested() {
        return BookingHistory.ofStatus(this, BookingActor.GUEST, null, null);
    }

    public BookingHistory confirm(Instant now) {
        requireStatus(BookingStatus.REQUESTED);
        requireBefore(now, rejectDueAt);
        return changeTo(BookingStatus.CONFIRMED, BookingActor.HOST, null, null, now);
    }

    public BookingHistory reject(String reason, Instant now) {
        requireStatus(BookingStatus.REQUESTED);
        requireBefore(now, rejectDueAt);
        return changeTo(BookingStatus.REJECTED, BookingActor.HOST, null, reason, now);
    }

    /** @param reasonCode 고르지 않았으면 null */
    public BookingHistory cancelByGuest(BookingReason reasonCode, String reasonText, BookingDeadlines deadlines,
            Instant now) {
        requireActive();
        requireBefore(now, guestCancelDueAt(deadlines));
        return changeTo(BookingStatus.CANCELLED_BY_GUEST, BookingActor.GUEST, reasonCode, reasonText, now);
    }

    public BookingHistory cancelByHost(String reason, BookingDeadlines deadlines, Instant now) {
        requireActive();
        requireBefore(now, hostCancelDueAt(deadlines));
        return changeTo(BookingStatus.CANCELLED_BY_HOST, BookingActor.HOST, null, reason, now);
    }

    /** 일정 취소에 따른 취소. 자동 거절 기한이 지난 신청도 바꾼다 (008 research R6) */
    BookingHistory cancelWithSchedule(String reason, Instant now) {
        requireActive();
        return changeTo(BookingStatus.CANCELLED_BY_HOST, BookingActor.HOST, null, reason, now);
    }

    /** 인원 줄이기. 금액은 신청 당시 가격으로 다시 계산한다 (008 FR-015) */
    public BookingHistory reducePeople(int people, long requestedVersion, BookingDeadlines deadlines, Instant now) {
        requireActive();
        requireBefore(now, guestCancelDueAt(deadlines));
        VersionCheck.requireSame(this, requestedVersion);
        if (people < 1 || people >= this.people) {
            throw BusinessException.invalidFields(
                    List.of(new ApiError.FieldError("people", "지금 인원보다 적은 1명 이상으로만 바꿀 수 있어요.")));
        }
        writePeople(people);
        this.lastChangedAt = now;
        return BookingHistory.ofPeople(this, BookingActor.GUEST);
    }

    public BookingHistory markNoShow(BookingDeadlines deadlines, Instant now) {
        requireStatus(BookingStatus.COMPLETED);
        requireBefore(now, deadlines.noShowDueAt());
        return changeTo(BookingStatus.NO_SHOW, BookingActor.HOST, null, null, now);
    }

    public BookingHistory withdrawNoShow(Instant now) {
        requireStatus(BookingStatus.NO_SHOW);
        requireBefore(now, noShowWithdrawDueAt());
        return changeTo(BookingStatus.COMPLETED, BookingActor.HOST, null, null, now);
    }

    /** 자동 거절 (008 FR-005). {@link #isExpired}일 때만 부른다 */
    public BookingHistory expire(Instant now) {
        requireStatus(BookingStatus.REQUESTED);
        requireReached(now, rejectDueAt);
        return changeTo(BookingStatus.REJECTED, BookingActor.SYSTEM, BookingReason.EXPIRED, null, now);
    }

    /** 마지막 회차 시작에 따른 완료 (008 FR-008). {@link #isCompletable}일 때만 부른다 */
    public BookingHistory complete(BookingDeadlines deadlines, Instant now) {
        requireStatus(BookingStatus.CONFIRMED);
        requireReached(now, deadlines.completeAt());
        return changeTo(BookingStatus.COMPLETED, BookingActor.SYSTEM, null, null, now);
    }

    public boolean isExpired(Instant now) {
        return status == BookingStatus.REQUESTED && !BookingDeadlines.isBefore(now, rejectDueAt);
    }

    public boolean isCompletable(BookingDeadlines deadlines, Instant now) {
        return status == BookingStatus.CONFIRMED && !BookingDeadlines.isBefore(now, deadlines.completeAt());
    }

    /** 지금 확정하거나 거절할 수 있는지 여부 */
    public boolean isConfirmable(Instant now) {
        return status == BookingStatus.REQUESTED && BookingDeadlines.isBefore(now, rejectDueAt);
    }

    public boolean isCancellableByGuest(BookingDeadlines deadlines, Instant now) {
        return status.isActive() && BookingDeadlines.isBefore(now, guestCancelDueAt(deadlines));
    }

    public boolean isReducible(BookingDeadlines deadlines, Instant now) {
        return people > 1 && isCancellableByGuest(deadlines, now);
    }

    public boolean isCancellableByHost(BookingDeadlines deadlines, Instant now) {
        return status.isActive() && BookingDeadlines.isBefore(now, hostCancelDueAt(deadlines));
    }

    public boolean isNoShowMarkable(BookingDeadlines deadlines, Instant now) {
        return status == BookingStatus.COMPLETED && BookingDeadlines.isBefore(now, deadlines.noShowDueAt());
    }

    public boolean isNoShowWithdrawable(Instant now) {
        return status == BookingStatus.NO_SHOW && BookingDeadlines.isBefore(now, noShowWithdrawDueAt());
    }

    /** 손님의 취소와 인원 줄이기 기한. 활성 예약이 아니면 null */
    public Instant guestCancelDueAt(BookingDeadlines deadlines) {
        return switch (status) {
            case REQUESTED -> rejectDueAt;
            case CONFIRMED -> deadlines.confirmedGuestCancelDueAt();
            default -> null;
        };
    }

    /** 호스트의 취소 기한. 활성 예약이 아니면 null */
    public Instant hostCancelDueAt(BookingDeadlines deadlines) {
        return switch (status) {
            case REQUESTED -> rejectDueAt;
            case CONFIRMED -> deadlines.confirmedHostCancelDueAt();
            default -> null;
        };
    }

    /** 노쇼를 철회할 수 있는 기한. 노쇼가 아니면 null */
    public Instant noShowWithdrawDueAt() {
        return status == BookingStatus.NO_SHOW ? BookingDeadlines.noShowWithdrawDueAt(lastChangedAt) : null;
    }

    private BookingHistory changeTo(BookingStatus next, BookingActor actor, BookingReason reasonCode,
            String reasonText, Instant now) {
        this.status = next;
        this.lastChangedAt = now;
        return BookingHistory.ofStatus(this, actor, reasonCode, reasonText);
    }

    private void writePeople(int people) {
        this.people = people;
        this.estimatedAmount = (long) unitPrice * people;
    }

    private void requireStatus(BookingStatus expected) {
        if (status != expected) {
            throw new AlreadyProcessedException(status);
        }
    }

    private void requireActive() {
        if (!status.isActive()) {
            throw new AlreadyProcessedException(status);
        }
    }

    private static void requireBefore(Instant now, Instant dueAt) {
        if (!BookingDeadlines.isBefore(now, dueAt)) {
            throw new BusinessException(ErrorCode.BOOKING_DEADLINE_PASSED, null, Map.of("dueAt", dueAt));
        }
    }

    private static void requireReached(Instant now, Instant dueAt) {
        if (BookingDeadlines.isBefore(now, dueAt)) {
            throw new IllegalStateException("아직 처리할 때가 아닌 예약");
        }
    }

    public String getBookingNumber() {
        return bookingNumber;
    }

    public long getMemberId() {
        return memberId;
    }

    public long getScheduleId() {
        return scheduleId;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public int getPeople() {
        return people;
    }

    public int getInitialPeople() {
        return initialPeople;
    }

    public int getUnitPrice() {
        return unitPrice;
    }

    public long getEstimatedAmount() {
        return estimatedAmount;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    /** 자동 거절 기한. 자동 확정으로 신청한 예약이면 null */
    public Instant getRejectDueAt() {
        return rejectDueAt;
    }

    public Instant getLastChangedAt() {
        return lastChangedAt;
    }
}
