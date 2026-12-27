package com.gachibook.program.schedule;

import com.gachibook.common.response.ApiError.FieldError;
import com.gachibook.common.time.ClockConfig;
import com.gachibook.program.ProgramContent;
import com.gachibook.program.ProgramType;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** 회차의 규칙 (006 FR-002, FR-004, research R4) */
public final class SessionRules {

    /** 요청 크기를 막는 기본값 */
    static final int MAX_SESSIONS = 100;

    // DB와 응답 형식이 다루지 못하는 먼 일시를 거르는 값. 업무 규칙이 아님
    private static final Instant TOO_FAR = Instant.parse("9999-01-01T00:00:00Z");

    private static final DateTimeFormatter MINUTE =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withZone(ClockConfig.KST);

    private SessionRules() {
    }

    /**
     * 새로 정한 회차의 입력 오류. 없으면 비어 있다
     *
     * @param program 유형과 소요 시간이 있는 내용
     */
    static List<FieldError> check(ProgramContent program, List<Instant> startAts, Instant now) {
        ProgramType type = program.getType();
        // 006 FR-002: 단회형은 회차 하나, 과정형은 둘 이상
        if (type == ProgramType.SINGLE && startAts.size() != 1) {
            return List.of(new FieldError("sessions", "단회형 프로그램의 일정은 회차가 하나여야 해요."));
        }
        if (type == ProgramType.COURSE && startAts.size() < 2) {
            return List.of(new FieldError("sessions", "과정형 프로그램의 일정은 회차가 2개 이상이어야 해요."));
        }
        List<FieldError> errors = new ArrayList<>();
        for (int i = 0; i < startAts.size(); i++) {
            String message = problemOf(program, startAts, i, now);
            if (message != null) {
                errors.add(new FieldError("sessions[" + i + "].startAt", message));
            }
        }
        return errors;
    }

    private static String problemOf(ProgramContent program, List<Instant> startAts, int index, Instant now) {
        Instant startAt = startAts.get(index);
        if (startAt.isAfter(TOO_FAR) || !startAt.equals(startAt.truncatedTo(ChronoUnit.MINUTES))) {
            return "일시를 분 단위로 다시 입력해 주세요.";
        }
        if (index == 0) {
            // 006 FR-004: 등록하자마자 예약이 마감되는 일정은 받지 않음
            if (!closeAt(startAt, program).isAfter(now)) {
                return closedMessage(closeHours(program), now);
            }
            // 006 FR-004: 첫 회차만 1년 안이면 됨
            Instant limit = now.atZone(ClockConfig.KST).plusYears(1).toInstant();
            return startAt.isAfter(limit) ? "첫 회차는 지금부터 1년 안이어야 해요." : null;
        }
        Instant previous = startAts.get(index - 1);
        if (!startAt.isAfter(previous)) {
            return "앞 회차보다 뒤의 일시를 입력해 주세요.";
        }
        return overlaps(previous, startAt, program.getDurationMinutes()) ? "앞 회차가 끝난 뒤의 일시를 입력해 주세요." : null;
    }

    private static String closedMessage(int closeHours, Instant now) {
        if (closeHours == 0) {
            return "지금보다 뒤의 일시를 입력해 주세요.";
        }
        Instant earliest = now.plus(Duration.ofHours(closeHours)).truncatedTo(ChronoUnit.MINUTES)
                .plus(Duration.ofMinutes(1));
        return "예약 마감(첫 회차 시작 %d시간 전)이 이미 지난 일시예요. %s부터 등록할 수 있어요."
                .formatted(closeHours, MINUTE.format(earliest));
    }

    /** 예약 마감 시각. 저장하지 않고 프로그램의 지금 값으로 계산해 모든 예정 일정에 바로 적용한다 (006 FR-012) */
    static Instant closeAt(Instant firstStartAt, ProgramContent program) {
        return firstStartAt.minus(Duration.ofHours(closeHours(program)));
    }

    // 작성 중 프로그램은 예약 마감이 비어 있을 수 있음. 그동안은 시작할 때 마감하는 것으로 봄
    private static int closeHours(ProgramContent program) {
        return program.getBookingCloseHours() == null ? 0 : program.getBookingCloseHours();
    }

    /** 소요 시간을 바꾸면 회차끼리 겹치게 되는지 여부 */
    public static boolean hasOverlap(ProgramSchedule schedule, int durationMinutes) {
        List<Instant> startAts = schedule.getStartAts();
        for (int i = 1; i < startAts.size(); i++) {
            if (overlaps(startAts.get(i - 1), startAts.get(i), durationMinutes)) {
                return true;
            }
        }
        return false;
    }

    // 앞 회차의 끝과 다음 회차의 시작이 같은 것은 겹침이 아님
    private static boolean overlaps(Instant previous, Instant next, int durationMinutes) {
        return Duration.between(previous, next).compareTo(Duration.ofMinutes(durationMinutes)) < 0;
    }
}
