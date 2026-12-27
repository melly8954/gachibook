package com.gachibook.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.program.ConfirmMode;
import com.gachibook.support.BookingApiTestBase;
import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** 운영자가 본 개인정보가 서버 로그에 남지 않는지 (012 FR-005, 011 quickstart "로그") */
@ExtendWith(OutputCaptureExtension.class)
class OperationsLogTest extends BookingApiTestBase {

    private static final String NAME = "남궁바다";
    private static final String PHONE = "01098765432";

    @Test
    void 검색과_상세와_내려받기의_개인정보는_로그에_없다(CapturedOutput output) throws Exception {
        long program = published(host(), singleForm(ConfirmMode.AUTO));
        long member = newMember(GUEST).getId();
        jdbc.sql("update member set name = ?, phone = ? where id = ?").params(NAME, PHONE, member).update();
        long booking = confirmedBooking(GUEST, newSchedule(program, DAY), 1);
        Staff admin = staff(Role.SUPER_ADMIN);
        String name = URLEncoder.encode(NAME, StandardCharsets.UTF_8);
        String members = "/api/admin/members";
        String bookings = "/api/admin/bookings";
        String memberQuery = "?name=" + name + "&email=" + GUEST;
        String bookingQuery = "?guestName=" + name + "&guestPhone=" + PHONE;
        List<String> secrets = new ArrayList<>(List.of(NAME, name, PHONE, "010-9876-5432", GUEST));
        LoggingSystem logging = LoggingSystem.get(getClass().getClassLoader());
        // 개발하면서 켤 수 있는 수준. 요청과 응답 본문을 문자열로 바꿔 남긴다
        logging.setLogLevel("org.springframework.web", LogLevel.DEBUG);
        try {
            assertThat(expectOk(admin.get(members + memberQuery)).get("items")).hasSize(1);
            assertThat(expectOk(admin.get(bookings + bookingQuery)).get("items")).hasSize(1);
            expectOk(admin.get(members + "/" + member));
            expectOk(admin.get(members + "/" + member + "/bookings"));
            expectOk(admin.get(bookings + "/" + booking));
            for (String path : List.of(members + "/exports" + memberQuery, bookings + "/exports" + bookingQuery,
                    members + "/original-exports" + memberQuery, bookings + "/original-exports" + bookingQuery)) {
                HttpResponse<byte[]> response = admin.postForFile(path, "{\"reason\":\"확인\"}");
                assertThat(response.statusCode()).as(path).isEqualTo(200);
                response.headers().firstValue("X-File-Password").ifPresent(secrets::add);
            }
        } finally {
            logging.setLogLevel("org.springframework.web", null);
        }

        assertThat(output.getAll()).contains("AdminMemberDetail[가림]", "AdminBookingDetail[가림]");
        assertThat(secrets).hasSize(7);
        for (String secret : secrets) {
            // 실패했을 때 값이 보고서에 남지 않게 참·거짓으로 비교
            assertThat(output.getAll().contains(secret)).isFalse();
        }
    }
}
