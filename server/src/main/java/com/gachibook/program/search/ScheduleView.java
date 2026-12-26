package com.gachibook.program.search;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** 손님에게 보이는 일정의 상태와 표시 (007 research R1) */
public record ScheduleView(Status status, int remainingSeats, List<Badge> badges) {

    private static final int LOW_SEATS = 2;
    private static final Duration SOON = Duration.ofHours(48);

    /** 일정의 상태. OPEN만 신청할 수 있다 */
    public enum Status {
        OPEN, SOLD_OUT, CLOSED
    }

    /** 카드에 붙는 표시 */
    public enum Badge {
        SEATS_LOW, DEADLINE_SOON, SOLD_OUT, CLOSED
    }

    static ScheduleView of(Instant firstStartAt, int closeHours, int capacity, int remainingSeats, Instant now) {
        Status status = statusOf(closeAt(firstStartAt, closeHours), remainingSeats, now);
        return new ScheduleView(status, remainingSeats, switch (status) {
            case OPEN -> warnings(closeAt(firstStartAt, closeHours), capacity, remainingSeats, now);
            case SOLD_OUT -> List.of(Badge.SOLD_OUT);
            case CLOSED -> List.of(Badge.CLOSED);
        });
    }

    /** 예약 마감 시각. 이 시각이 되면 신청할 수 없다 */
    public static Instant closeAt(Instant firstStartAt, int closeHours) {
        return firstStartAt.minus(Duration.ofHours(closeHours));
    }

    // 정원은 취소가 나오면 다시 비지만 마감은 되돌아오지 않으므로 마감을 먼저 알림
    private static Status statusOf(Instant closeAt, int remainingSeats, Instant now) {
        if (!closeAt.isAfter(now)) {
            return Status.CLOSED;
        }
        return remainingSeats > 0 ? Status.OPEN : Status.SOLD_OUT;
    }

    private static List<Badge> warnings(Instant closeAt, int capacity, int remainingSeats, Instant now) {
        List<Badge> badges = new ArrayList<>();
        // 정원에 상한이 없어 int로 곱하면 넘침
        if (remainingSeats <= LOW_SEATS || remainingSeats * 10L <= capacity * 3L) {
            badges.add(Badge.SEATS_LOW);
        }
        if (!closeAt.isAfter(now.plus(SOON))) {
            badges.add(Badge.DEADLINE_SOON);
        }
        return List.copyOf(badges);
    }
}
