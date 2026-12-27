package com.gachibook.booking.admin;

import com.gachibook.audit.access.AccessConditions;
import com.gachibook.audit.access.AccessRecorder;
import com.gachibook.audit.access.AuditScreen;
import com.gachibook.common.export.ExcelFile;
import com.gachibook.common.export.ExportLimit;
import com.gachibook.common.export.ExportedFile;
import com.gachibook.common.export.PhoneFormat;
import com.gachibook.common.export.StatusName;
import com.gachibook.common.privacy.PhoneMask;
import com.gachibook.common.time.ClockConfig;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 예약 목록 내려받기 (011 FR-005, research R7, R9)
 *
 * <p>기록하지 못하면 파일도 나가지 않게 조회, 파일 만들기, 접근 기록을 트랜잭션 하나에서 끝낸다(012 FR-006).
 */
@Service
@Transactional
public class BookingExportService {

    private static final List<String> HEADERS = List.of("예약 번호", "프로그램", "호스트", "첫 회차 일시", "예약자 이름",
            "예약자 연락처", "인원", "상태", "신청 시각");
    private static final String WITHDRAWN = "탈퇴한 회원";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .withZone(ClockConfig.KST);

    private final AdminBookingQuery bookings;
    private final ExportLimit limit;
    private final AccessRecorder access;
    private final Clock clock;

    public BookingExportService(AdminBookingQuery bookings, ExportLimit limit, AccessRecorder access,
            Clock clock) {
        this.bookings = bookings;
        this.limit = limit;
        this.access = access;
        this.clock = clock;
    }

    /** 예약자의 연락처를 가린 파일 */
    public ExportedFile export(AdminBookingQuery.Condition condition, long operatorId) {
        return create(condition, false, null, operatorId);
    }

    /** 가리지 않고 열기 비밀번호를 건 파일 */
    public ExportedFile exportOriginal(AdminBookingQuery.Condition condition, String reason, long operatorId) {
        return create(condition, true, reason, operatorId);
    }

    private ExportedFile create(AdminBookingQuery.Condition condition, boolean original, String reason,
            long operatorId) {
        List<AdminBookingQuery.ExportRow> rows = bookings.findForExport(condition, limit.rowsToRead());
        limit.check(rows);
        ExcelFile file = new ExcelFile("예약", HEADERS, rows.stream().map(row -> cells(row, original)).toList());
        access.recordExport(operatorId, AuditScreen.A_12, conditionsOf(condition), rows.size(), original, reason);
        Instant now = clock.instant();
        return original ? ExportedFile.original("예약목록", file, now) : ExportedFile.masked("예약목록", file, now);
    }

    // 이름은 A-12의 조건 이름과 같음
    private static AccessConditions conditionsOf(AdminBookingQuery.Condition condition) {
        return new AccessConditions().name("호스트", condition.activityName())
                .plain("프로그램", condition.programTitle())
                .plain("상태", condition.status() == null ? null : StatusName.ofBooking(condition.status()))
                .plain("기간 기준", condition.dateBasis() == null ? null : switch (condition.dateBasis()) {
                    case FIRST_SESSION -> "첫 회차 일시";
                    case REQUESTED -> "신청 시각";
                }).plain("시작일", condition.from()).plain("종료일", condition.to())
                .plain("예약 번호", condition.bookingNumber()).name("예약자 이름", condition.guestName())
                .phone("예약자 연락처", condition.guestPhone());
    }

    private static List<Object> cells(AdminBookingQuery.ExportRow row, boolean original) {
        return Arrays.asList(row.bookingNumber(), row.programTitle(),
                row.hostActivityName() == null ? WITHDRAWN : row.hostActivityName(),
                TIME.format(row.firstSessionStartAt()), row.guestName() == null ? WITHDRAWN : row.guestName(),
                phoneOf(row, original), row.people(), StatusName.ofBooking(row.status()),
                TIME.format(row.requestedAt()));
    }

    private static String phoneOf(AdminBookingQuery.ExportRow row, boolean original) {
        if (row.guestPhone() == null) {
            return null;
        }
        return original ? PhoneFormat.format(row.guestPhone()) : PhoneMask.mask(row.guestPhone());
    }
}
