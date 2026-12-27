package com.gachibook.audit.access;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.AuditLogs;
import com.gachibook.support.AuditLogs.AccessLog;
import com.gachibook.support.BookingApiTestBase;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 호스트가 예약자의 정보를 본 기록 (012 FR-012, research R9) */
class HostAccessLogTest extends BookingApiTestBase {

    private static final String LEAVING = "leaving@example.com";
    private static final String ERASED = "erased@example.com";

    private AuditLogs logs;
    private App host;
    private long hostId;
    private ProgramSchedule schedule;
    // 같은 손님은 한 일정에 하나만 예약할 수 있음
    private ProgramSchedule another;

    @BeforeEach
    void bookedProgram() throws Exception {
        logs = new AuditLogs(jdbc);
        host = host();
        hostId = memberId(EMAIL);
        long program = published(host, singleForm(ConfirmMode.APPROVAL));
        schedule = newSchedule(program, DAY.multipliedBy(3));
        another = newSchedule(program, DAY.multipliedBy(4));
        newMember(GUEST);
    }

    @Test
    void 목록은_이름이_보인_예약자를_한_번씩_담아_하나만_남는다() throws Exception {
        requestedBooking(GUEST, schedule, 1);
        requestedBooking(GUEST, another, 1);
        newMember(LEAVING);
        requestedBooking(LEAVING, schedule, 1);
        long leaving = memberId(LEAVING);
        jdbc.sql("""
                update member set status = 'WITHDRAWING', withdrawn_at = now(),
                                  deletion_scheduled_at = now() - interval '1 day' where id = ?""").param(leaving)
                .update();
        newMember(ERASED);
        requestedBooking(ERASED, schedule, 1);
        erase(memberId(ERASED));

        expectOk(host.get(HOST_BOOKINGS));

        AccessLog log = only();
        assertThat(log.kind()).isEqualTo("LIST");
        assertThat(log.actorType()).isEqualTo("HOST");
        assertThat(log.screen()).isEqualTo("H-07");
        assertThat(log.subjects()).containsExactlyInAnyOrder(memberId(GUEST), leaving);
        assertThat(log.conditions()).isEmpty();
        assertThat(log.operatorId()).isNull();
        assertThat(log.clientAddress()).isIn("127.0.0.1", "0:0:0:0:0:0:0:1");
        assertThat(log.createdAt()).isEqualTo(time.instant());
    }

    @Test
    void 아무도_보이지_않은_목록은_검색했을_때만_남는다() throws Exception {
        expectOk(host.get(HOST_BOOKINGS));
        expectOk(host.get(HOST_BOOKINGS + "?q=" + encoded("  ")));
        expectOk(host.get(HOST_BOOKINGS + "/pending-count"));
        expectOk(host.get(HOST_BOOKINGS + "/filter-options"));
        assertThat(logs.accessesOfHost(hostId)).isEmpty();

        expectOk(host.get(HOST_BOOKINGS + "?q=" + encoded("남궁지움")));

        assertThat(only().kind()).isEqualTo("SEARCH");
        assertThat(only().subjects()).isEmpty();
        assertThat(only().conditions()).containsExactly("예약 번호·이름·연락처: 남***");
    }

    @Test
    void 검색어가_번호이면_연락처의_규칙으로_가린다() throws Exception {
        requestedBooking(GUEST, schedule, 1);
        jdbc.sql("update member set phone = '01098765432' where id = ?").param(memberId(GUEST)).update();

        expectOk(host.get(HOST_BOOKINGS + "?q=010-9876-5432"));
        expectOk(host.get(HOST_BOOKINGS + "?q=9876"));

        List<AccessLog> found = logs.accessesOfHost(hostId);
        assertThat(found).extracting(AccessLog::kind).containsExactly("LIST", "LIST");
        assertThat(found).extracting(AccessLog::conditions).containsExactly(
                List.of("예약 번호·이름·연락처: 010-****-5432"), List.of("예약 번호·이름·연락처: ****76"));
    }

    @Test
    void 상세와_상세를_돌려주는_처리는_하나씩_남는다() throws Exception {
        long confirmed = requestedBooking(GUEST, schedule, 1);
        long rejected = requestedBooking(GUEST, another, 1);
        expectOk(host.get(HOST_BOOKINGS + "/" + confirmed));
        expectOk(process(host, confirmed, "confirmation"));
        expectOk(process(host, confirmed, "cancellation", "사정이 생겼습니다."));
        expectOk(process(host, rejected, "rejection", "자리가 없습니다."));
        expectDetails(4);

        long finished = confirmedBooking(GUEST, schedule, 1);
        time.advance(DAY.multipliedBy(3).plus(Duration.ofHours(3)));
        setBookingStatus(finished, "COMPLETED");
        host = again(EMAIL);
        expectOk(process(host, finished, "no-show"));
        expectOk(process(host, finished, "no-show-withdrawal"));
        expectDetails(6);
    }

    @Test
    void 개인정보가_보이지_않은_것은_남지_않는다() throws Exception {
        long pending = requestedBooking(GUEST, schedule, 1);
        // 여러 건 확정은 건수만 돌려줌
        expectOk(host.post(HOST_BOOKINGS + "/confirmations", body(Map.of("bookingIds", List.of(pending)))));
        expectError(host.get(HOST_BOOKINGS + "/0"), 404, "NOT_FOUND");
        expectError(process(host, pending, "confirmation"), 409, "ALREADY_PROCESSED");
        erase(memberId(GUEST));
        expectOk(host.get(HOST_BOOKINGS + "/" + pending));

        assertThat(logs.accessesOfHost(hostId)).isEmpty();
    }

    private void expectDetails(int count) {
        List<AccessLog> found = logs.accessesOfHost(hostId);
        assertThat(found).hasSize(count).extracting(AccessLog::kind).containsOnly("DETAIL");
        assertThat(found).extracting(AccessLog::screen).containsOnly("H-08");
        assertThat(found).extracting(AccessLog::subjects).containsOnly(List.of(memberId(GUEST)));
    }

    private AccessLog only() {
        List<AccessLog> found = logs.accessesOfHost(hostId);
        assertThat(found).hasSize(1);
        return found.getFirst();
    }

    private static String encoded(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
