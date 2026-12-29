package com.gachibook.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.program.ConfirmMode;
import com.gachibook.support.BookingApiTestBase;
import java.io.ByteArrayInputStream;
import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.apache.poi.poifs.crypt.Decryptor;
import org.apache.poi.poifs.crypt.EncryptionInfo;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

/** 회원과 예약 목록의 내려받기 (011 FR-005, SC-001, operations-api 4장) */
@TestPropertySource(properties = "gachibook.export.max-rows=3")
class ExportApiTest extends BookingApiTestBase {

    private static final String MEMBERS = "/api/admin/members";
    private static final String ADMIN_BOOKINGS = "/api/admin/bookings";
    private static final String MEMBER_COLUMNS = "이름|이메일|연락처|가입일|호스트 여부|상태|삭제 예정일";
    private static final String BOOKING_COLUMNS =
            "예약 번호|프로그램|호스트|첫 회차 일시|예약자 이름|예약자 연락처|인원|상태|신청 시각";
    private static final String REASON = "{\"reason\":\"정산 확인\"}";

    private Staff staff;
    private Staff superAdmin;

    @BeforeEach
    void login() {
        staff = staff(Role.OPERATIONS);
        superAdmin = staff(Role.SUPER_ADMIN);
    }

    private void people() {
        person("b@example.com", "박하늘", "01012345678", "2027-01-03T00:00:00+09:00");
        person("abc@example.com", "이바다", "0111234567", "2027-01-01T23:59:59+09:00");
        person("hong@example.com", "김바다", "01098765432", "2027-01-02T12:00:00+09:00");
        jdbc.sql("""
                insert into host (member_id, kind, activity_name, intro, phone, status, approved_at, version,
                                  created_at, updated_at)
                values (?, 'INDIVIDUAL', '활동명', '소개', '021234567', 'ACTIVE', now(), 0, now(), now())""")
                .param(memberId("b@example.com")).update();
        jdbc.sql("""
                        update member set status = 'WITHDRAWING', withdrawn_at = ?::timestamptz,
                               deletion_scheduled_at = ?::timestamptz where email = ?""")
                .params("2027-01-01T00:00:00+09:00", "2027-01-08T00:00:00+09:00", "hong@example.com").update();
    }

    private void person(String email, String name, String phone, String joinedAt) {
        jdbc.sql("update member set name = ?, phone = ?, created_at = ?::timestamptz where id = ?")
                .params(name, phone, joinedAt, newMember(email).getId()).update();
    }

    /** 신청 순서대로 이손님의 신청됨, 탈퇴한 회원의 확정됨 */
    private void reservations() throws Exception {
        App host = host();
        Map<String, Object> form = with(singleForm(ConfirmMode.AUTO), "title", "=1+1");
        long program = published(host, form);
        person(GUEST, "이손님", "01098765432", "2027-01-01T00:00:00+09:00");
        newMember("left@example.com");
        requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(5), DAY.multipliedBy(6)), 2);
        time.advance(Duration.ofMinutes(5));
        confirmedBooking("left@example.com", newSchedule(program, DAY.multipliedBy(7)), 1);
        erase(memberId("left@example.com"));
    }

    @Test
    void 가린_회원_파일은_목록과_같다() throws Exception {
        people();

        HttpResponse<byte[]> response = file(staff, MEMBERS + "/exports?sort=name,desc&size=20&page=5", "{}");

        assertThat(rows(open(response))).containsExactly(MEMBER_COLUMNS,
                "김바다|ho***@example.com|010-****-5432|2027-01-02|아니요|탈퇴 유예|2027-01-08",
                "박하늘|b***@example.com|010-****-5678|2027-01-03|예|활성|",
                "이바다|ab***@example.com|011-****-4567|2027-01-01|아니요|활성|");
        expectHeaders(response, "회원목록_20270105_1200.xlsx");
        assertThat(response.headers().firstValue("X-File-Password")).isEmpty();

        assertThat(rows(open(file(staff, MEMBERS + "/exports?name=" + encoded("바다") + "&status=ACTIVE", "{}"))))
                .hasSize(2).last().asString().startsWith("이바다|");
    }

    @Test
    void 가린_예약_파일은_목록과_같다() throws Exception {
        reservations();
        List<String> numbers = expectOk(staff.get(ADMIN_BOOKINGS)).get("items").valueStream()
                .map(row -> row.get("bookingNumber").asString()).toList();

        HttpResponse<byte[]> response = file(staff, ADMIN_BOOKINGS + "/exports", "{}");

        XSSFWorkbook book = open(response);
        assertThat(rows(book)).containsExactly(BOOKING_COLUMNS,
                numbers.get(0) + "|=1+1|흙과손|2027-01-12 12:05|탈퇴한 회원||1|예약 확정|2027-01-05 12:05",
                numbers.get(1) + "|=1+1|흙과손|2027-01-10 12:00|이손님|010-****-5432|2|확정 대기|2027-01-05 12:00");
        assertThat(book.getSheetAt(0).getRow(1).getCell(1).getCellType()).isEqualTo(CellType.STRING);
        assertThat(book.getSheetAt(0).getRow(1).getCell(6).getCellType()).isEqualTo(CellType.NUMERIC);
        expectHeaders(response, "예약목록_20270105_1205.xlsx");
        assertThat(response.headers().firstValue("X-File-Password")).isEmpty();

        assertThat(rows(open(file(staff, ADMIN_BOOKINGS + "/exports?guestPhone=010-9876", "{}")))).hasSize(2);
        expectInvalid(staff.post(ADMIN_BOOKINGS + "/exports?from=2027-01-05", "{}"), "dateBasis");
    }

    // 011 research R5: 탈퇴한 호스트의 활동명도 남지 않음
    @Test
    void 탈퇴한_호스트의_예약에는_활동명이_없다() throws Exception {
        reservations();
        erase(memberId(EMAIL));

        assertThat(rows(open(file(staff, ADMIN_BOOKINGS + "/exports", "{}")))).last().asString()
                .contains("|=1+1|탈퇴한 회원|2027-01-10 12:00|이손님|");
    }

    @Test
    void 원본은_매번_다른_비밀번호로만_열린다() throws Exception {
        people();

        HttpResponse<byte[]> first = file(superAdmin, MEMBERS + "/original-exports?host=true", REASON);
        HttpResponse<byte[]> second = file(superAdmin, MEMBERS + "/original-exports?host=true", REASON);

        String password = password(first);
        assertThat(password).hasSize(16).isNotEqualTo(password(second));
        assertThat(decrypt(first, password(second))).isNull();
        assertThat(rows(decrypt(first, password))).containsExactly(MEMBER_COLUMNS,
                "박하늘|b@example.com|010-1234-5678|2027-01-03|예|활성|");
        expectHeaders(first, "회원목록_원본_20270105_1200.xlsx");
    }

    @Test
    void 예약_원본에는_가리지_않은_연락처가_있다() throws Exception {
        reservations();

        HttpResponse<byte[]> response = file(superAdmin, ADMIN_BOOKINGS + "/original-exports", REASON);

        List<String> rows = rows(decrypt(response, password(response)));
        assertThat(rows).hasSize(3).last().asString().contains("|이손님|010-9876-5432|2|");
        assertThat(rows.get(1)).contains("|탈퇴한 회원||1|");
        expectHeaders(response, "예약목록_원본_20270105_1205.xlsx");
    }

    @ParameterizedTest
    @ValueSource(strings = {MEMBERS, ADMIN_BOOKINGS})
    void 사유는_1자에서_500자까지다(String list) throws Exception {
        String path = list + "/original-exports";
        for (String body : List.of("{}", body(Map.of("reason", "  ")), body(Map.of("reason", "가".repeat(501))))) {
            expectInvalid(superAdmin.post(path, body), "reason");
        }
        assertThat(superAdmin.post(path, body(Map.of("reason", "가".repeat(500)))).statusCode()).isEqualTo(200);
    }

    @Test
    void 상한을_넘으면_파일을_만들지_않는다() throws Exception {
        people();
        assertThat(rows(open(file(staff, MEMBERS + "/exports", "{}")))).hasSize(4);
        newMember(GUEST);

        for (HttpResponse<String> response : List.of(staff.post(MEMBERS + "/exports", "{}"),
                superAdmin.post(MEMBERS + "/original-exports", REASON))) {
            JsonNode error = expectError(response, 422, "EXPORT_LIMIT_EXCEEDED");
            assertThat(error.at("/details/limit").asInt()).isEqualTo(3);
            assertThat(error.get("message").asString())
                    .isEqualTo("한 번에 내려받을 수 있는 건수를 넘었습니다. 조건을 좁혀 주십시오.");
            assertThat(response.headers().firstValue("X-File-Password")).isEmpty();
        }
        assertThat(rows(open(file(staff, MEMBERS + "/exports?host=true", "{}")))).hasSize(2);
    }

    @Test
    void 예약도_상한을_넘으면_거절한다() throws Exception {
        reservations();
        long program = jdbc.sql("select id from program").query(Long.class).single();
        requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(8)), 1);
        assertThat(rows(open(file(staff, ADMIN_BOOKINGS + "/exports", "{}")))).hasSize(4);
        requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(9)), 1);

        expectError(staff.post(ADMIN_BOOKINGS + "/exports", "{}"), 422, "EXPORT_LIMIT_EXCEEDED");
        expectError(superAdmin.post(ADMIN_BOOKINGS + "/original-exports", REASON), 422, "EXPORT_LIMIT_EXCEEDED");
    }

    @Test
    void 결과가_없으면_머리_행만_있다() throws Exception {
        assertThat(rows(open(file(staff, MEMBERS + "/exports", "{}")))).containsExactly(MEMBER_COLUMNS);
        assertThat(rows(open(file(staff, ADMIN_BOOKINGS + "/exports", "{}")))).containsExactly(BOOKING_COLUMNS);
    }

    private static HttpResponse<byte[]> file(Staff staff, String path, String body) throws Exception {
        HttpResponse<byte[]> response = staff.postForFile(path, body);
        assertThat(response.statusCode()).as(new String(response.body(), StandardCharsets.UTF_8)).isEqualTo(200);
        return response;
    }

    private static void expectHeaders(HttpResponse<byte[]> response, String name) {
        assertThat(response.headers().firstValue("Content-Type"))
                .hasValue("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        assertThat(response.headers().allValues("Cache-Control")).containsExactly("no-store");
        assertThat(response.headers().firstValue("Content-Disposition").orElse("")).startsWith("attachment;")
                .contains("filename*=UTF-8''" + encoded(name));
    }

    private static String password(HttpResponse<byte[]> response) {
        return response.headers().firstValue("X-File-Password").orElseThrow();
    }

    private static XSSFWorkbook open(HttpResponse<byte[]> response) throws Exception {
        return new XSSFWorkbook(new ByteArrayInputStream(response.body()));
    }

    /** 비밀번호가 맞지 않으면 null */
    private static XSSFWorkbook decrypt(HttpResponse<byte[]> response, String password) throws Exception {
        try (POIFSFileSystem file = new POIFSFileSystem(new ByteArrayInputStream(response.body()))) {
            Decryptor decryptor = Decryptor.getInstance(new EncryptionInfo(file));
            return decryptor.verifyPassword(password) ? new XSSFWorkbook(decryptor.getDataStream(file)) : null;
        }
    }

    private static List<String> rows(XSSFWorkbook book) {
        List<String> rows = new ArrayList<>();
        int columns = book.getSheetAt(0).getRow(0).getLastCellNum();
        book.getSheetAt(0).forEach(row -> rows.add(String.join("|", IntStream.range(0, columns)
                .mapToObj(column -> text((XSSFRow) row, column)).toList())));
        return rows;
    }

    private static String text(XSSFRow row, int column) {
        if (row.getCell(column) == null) {
            return "";
        }
        return row.getCell(column).getCellType() == CellType.NUMERIC
                ? String.valueOf((int) row.getCell(column).getNumericCellValue())
                : row.getCell(column).getStringCellValue();
    }

    private static String encoded(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
