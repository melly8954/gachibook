package com.gachibook.booking.core;

import com.gachibook.common.persistence.RecordEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** 예약의 상태와 인원이 바뀐 이력 (008 data-model 3장). {@link Booking}의 메서드만 만든다 */
@Entity
public class BookingHistory extends RecordEntity {

    /** 호스트가 쓰는 사유의 최대 길이 */
    public static final int REASON_MAX_LENGTH = 500;

    /** 바뀐 것 */
    public enum Kind {
        STATUS, PEOPLE
    }

    @Column(nullable = false, updatable = false)
    private long bookingId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private Kind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private BookingActor actor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private BookingStatus status;

    @Column(nullable = false, updatable = false)
    private int people;

    @Enumerated(EnumType.STRING)
    @Column(updatable = false, length = 20)
    private BookingReason reasonCode;

    @Column(length = REASON_MAX_LENGTH)
    private String reasonText;

    protected BookingHistory() {
    }

    private BookingHistory(Booking booking, Kind kind, BookingActor actor, BookingReason reasonCode,
            String reasonText) {
        this.bookingId = booking.getId();
        this.kind = kind;
        this.actor = actor;
        this.status = booking.getStatus();
        this.people = booking.getPeople();
        this.reasonCode = reasonCode;
        this.reasonText = reasonText;
    }

    static BookingHistory ofStatus(Booking booking, BookingActor actor, BookingReason reasonCode, String reasonText) {
        return new BookingHistory(booking, Kind.STATUS, actor, reasonCode, reasonText);
    }

    static BookingHistory ofPeople(Booking booking, BookingActor actor) {
        return new BookingHistory(booking, Kind.PEOPLE, actor, null, null);
    }

    public Kind getKind() {
        return kind;
    }

    public BookingActor getActor() {
        return actor;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public int getPeople() {
        return people;
    }

    public BookingReason getReasonCode() {
        return reasonCode;
    }

    public String getReasonText() {
        return reasonText;
    }
}
