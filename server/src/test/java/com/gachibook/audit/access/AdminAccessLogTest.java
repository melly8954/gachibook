package com.gachibook.audit.access;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.program.ConfirmMode;
import com.gachibook.support.AuditLogs;
import com.gachibook.support.AuditLogs.AccessLog;
import com.gachibook.support.BookingApiTestBase;
import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/** 운영자가 회원의 개인정보를 본 기록 (012 FR-002, integration 2장) */
@TestPropertySource(properties = "gachibook.export.max-rows=3")
class AdminAccessLogTest extends BookingApiTestBase {

    private static final String MEMBERS = "/api/admin/members";
    private static final String ADMIN_BOOKINGS = "/api/admin/bookings";

    private AuditLogs logs;
    private Staff staff;

    @BeforeEach
    void operator() {
        logs = new AuditLogs(jdbc);
        staff = staff(Role.OPERATIONS);
    }

    @Test
    void 원본이_보이는_상세는_열_때마다_남는다() throws Exception {
        App host = host();
        long review = nameRequested(host, "물레방");
        newMember(GUEST);
        long booking = requestedBooking(GUEST, newSchedule(published(host, singleForm(ConfirmMode.APPROVAL)), DAY), 1);
        long hostId = memberId(EMAIL);
        long guestId = memberId(GUEST);

        expectOk(staff.get(REVIEWS + "/" + review));
        expectOk(staff.get(HOSTS + "/" + hostId));
        expectOk(staff.get(MEMBERS + "/" + guestId));
        expectOk(staff.get(ADMIN_BOOKINGS + "/" + booking));
        expectOk(staff.get(ADMIN_BOOKINGS + "/" + booking));

        List<AccessLog> found = logs.accessesOf(staff.id());
        assertThat(found).extracting(AccessLog::kind).containsOnly("DETAIL");
        assertThat(found).extracting(AccessLog::screen).containsExactly("A-05", "A-07", "A-09", "A-13", "A-13");
        assertThat(found).extracting(AccessLog::subjects).containsExactly(List.of(hostId), List.of(hostId),
                List.of(guestId), List.of(guestId), List.of(guestId));
        AccessLog log = found.getFirst();
        assertThat(log.actorType()).isEqualTo("OPERATOR");
        assertThat(log.operatorName()).isEqualTo("김운영");
        assertThat(log.operatorEmail()).isEqualTo(operators.findById(staff.id()).orElseThrow().getEmail());
        assertThat(log.clientAddress()).isIn("127.0.0.1", "0:0:0:0:0:0:0:1");
        assertThat(log.createdAt()).isEqualTo(time.instant());
        assertThat(log.hostMemberId()).isNull();
    }

    @Test
    void 탈퇴한_예약자의_예약을_열어도_남는다() throws Exception {
        newMember(GUEST);
        long booking = requestedBooking(GUEST,
                newSchedule(published(host(), singleForm(ConfirmMode.APPROVAL)), DAY), 1);
        long guestId = memberId(GUEST);
        erase(guestId);

        assertThat(expectOk(staff.get(ADMIN_BOOKINGS + "/" + booking)).get("guest").isNull()).isTrue();

        assertThat(only().screen()).isEqualTo("A-13");
        assertThat(only().subjects()).containsExactly(guestId);
    }

    @Test
    void 없는_번호와_개인정보로_찾지_않은_조회는_남지_않는다() throws Exception {
        for (String path : List.of(REVIEWS, HOSTS, MEMBERS, ADMIN_BOOKINGS)) {
            expectError(staff.get(path + "/0"), 404, "NOT_FOUND");
            expectOk(staff.get(path));
        }
        expectOk(staff.get(HOSTS + "?memberName=" + encoded("  ") + "&activityName=" + encoded("흙과손")));
        expectOk(staff.get(MEMBERS + "?name=&email=&host=true"));
        expectOk(staff.get(ADMIN_BOOKINGS + "?guestName=&guestPhone=&bookingNumber=2701&programTitle=" + encoded("물레")
                + "&activityName=" + encoded("흙과손")));
        expectOk(staff.get(REVIEWS + "?activityName=" + encoded("흙과손")));

        assertThat(logs.accessesOf(staff.id())).isEmpty();
    }

    @Test
    void 개인정보로_찾은_목록은_항목과_가린_검색어가_남는다() throws Exception {
        // 결과가 없어도 남음
        expectOk(staff.get(HOSTS + "?memberName=" + encoded(" 남궁지움 ") + "&activityName=" + encoded("흙과손")));
        expectOk(staff.get(MEMBERS + "?name=" + encoded("남궁지움") + "&email=namgung@example.com&status=ACTIVE"));
        expectOk(staff.get(ADMIN_BOOKINGS + "?guestName=" + encoded("남궁지움") + "&guestPhone=010-9876-5432"));
        expectOk(staff.get(ADMIN_BOOKINGS + "?guestPhone=5432&page=2"));

        List<AccessLog> found = logs.accessesOf(staff.id());
        assertThat(found).extracting(AccessLog::kind).containsOnly("SEARCH");
        assertThat(found).extracting(AccessLog::screen).containsExactly("A-06", "A-08", "A-12", "A-12");
        assertThat(found).extracting(AccessLog::conditions).containsExactly(List.of("이름: 남***"),
                List.of("이름: 남***", "이메일: na***@example.com"),
                List.of("예약자 이름: 남***", "예약자 연락처: 010-****-5432"), List.of("예약자 연락처: ****32"));
        assertThat(found).extracting(AccessLog::subjects).containsOnly(List.of());
        assertThat(everything()).doesNotContain("남궁", "namgung", "9876");
    }

    @Test
    void 가린_파일은_조건과_건수가_남는다() throws Exception {
        newMember(EMAIL);
        newMember(GUEST);

        expectFile(staff.post(MEMBERS + "/exports", "{}"));
        expectFile(staff.post(MEMBERS + "/exports?name=" + encoded("남궁지움")
                + "&email=namgung&joinedFrom=2027-01-01&joinedTo=2027-01-31&host=true&status=WITHDRAWING", "{}"));
        expectFile(staff.post(ADMIN_BOOKINGS + "/exports?activityName=" + encoded("흙과손") + "&programTitle="
                + encoded("물레") + "&status=REQUESTED&dateBasis=REQUESTED&from=2027-01-01&to=2027-01-31"
                + "&bookingNumber=2701&guestName=" + encoded("남궁지움") + "&guestPhone=01098765432", "{}"));

        List<AccessLog> found = logs.accessesOf(staff.id());
        assertThat(found).extracting(AccessLog::kind).containsOnly("EXPORT");
        assertThat(found).extracting(AccessLog::original).containsOnly(false);
        assertThat(found).extracting(AccessLog::reason).containsOnlyNulls();
        assertThat(found).extracting(AccessLog::screen).containsExactly("A-08", "A-08", "A-12");
        assertThat(found).extracting(AccessLog::resultCount).containsExactly(2, 0, 0);
        assertThat(found).extracting(AccessLog::conditions).containsExactly(List.of(),
                List.of("이름: 남***", "이메일: na***", "가입일 시작: 2027-01-01", "가입일 끝: 2027-01-31",
                        "호스트 여부: 예", "상태: 탈퇴 유예"),
                List.of("호스트: 흙***", "프로그램: 물레", "상태: 확정 대기", "기간 기준: 신청 시각", "시작일: 2027-01-01",
                        "종료일: 2027-01-31", "예약 번호: 2701", "예약자 이름: 남***", "예약자 연락처: 010-****-5432"));
        assertThat(everything()).doesNotContain("남궁", "namgung", "9876", "흙과손");
    }

    @Test
    void 원본_파일은_사유가_남고_열기_비밀번호는_남지_않는다() throws Exception {
        newMember(EMAIL);
        staff = staff(Role.SUPER_ADMIN);

        for (String list : List.of(MEMBERS, ADMIN_BOOKINGS)) {
            HttpResponse<String> response = staff.post(list + "/original-exports", "{\"reason\":\" 정산 확인 \"}");
            expectFile(response);
            assertThat(everything()).doesNotContain(response.headers().firstValue("X-File-Password").orElseThrow());
        }

        List<AccessLog> found = logs.accessesOf(staff.id());
        assertThat(found).extracting(AccessLog::screen).containsExactly("A-08", "A-12");
        assertThat(found).extracting(AccessLog::original).containsOnly(true);
        assertThat(found).extracting(AccessLog::reason).containsOnly("정산 확인");
        assertThat(found).extracting(AccessLog::resultCount).containsExactly(1, 0);
    }

    @Test
    void 상한을_넘은_내려받기는_남지_않는다() throws Exception {
        for (int i = 0; i < 4; i++) {
            newMember("m" + i + "@example.com");
        }

        expectError(staff.post(MEMBERS + "/exports", "{}"), 422, "EXPORT_LIMIT_EXCEEDED");

        assertThat(logs.accessesOf(staff.id())).isEmpty();
    }

    private AccessLog only() {
        List<AccessLog> found = logs.accessesOf(staff.id());
        assertThat(found).hasSize(1);
        return found.getFirst();
    }

    private String everything() {
        return String.join("\n", jdbc.sql("select a::text from access_log a where operator_id = ?").param(staff.id())
                .query(String.class).list());
    }

    private static void expectFile(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Disposition")).isPresent();
    }

    private static String encoded(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
