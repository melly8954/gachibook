package com.gachibook.booking.link;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.support.BookingApiTestBase;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 활성 예약이 있을 때의 탈퇴와 그만두기 (004 FR-004, 005 FR-008) */
class BookingWithdrawalTest extends BookingApiTestBase {

    private App host;
    private App guest;
    private long program;
    private long booking;

    @BeforeEach
    void data() throws Exception {
        host = host();
        guest = loggedIn(GUEST);
        program = published(host, singleForm(ConfirmMode.APPROVAL));
        booking = requestedBooking(GUEST, newSchedule(program, DAY.multipliedBy(10)), 1);
    }

    @Test
    void 활성_예약이_있는_손님은_탈퇴할_수_없다() throws Exception {
        expectBlocked(withdraw(guest), "MEMBER_WITHDRAWAL_BLOCKED", "ACTIVE_BOOKING");
        setBookingStatus(booking, "CONFIRMED");
        expectBlocked(withdraw(guest), "MEMBER_WITHDRAWAL_BLOCKED", "ACTIVE_BOOKING");
        expectOk(guest.me());

        setBookingStatus(booking, "COMPLETED");
        expectOk(withdraw(guest));
    }

    @Test
    void 활성_예약을_받은_호스트는_탈퇴하거나_그만둘_수_없다() throws Exception {
        expectBlocked(withdraw(host), "MEMBER_WITHDRAWAL_BLOCKED", "PUBLIC_PROGRAM", "HOST_ACTIVE_BOOKING");
        expectBlocked(resign(host), "HOST_RESIGN_BLOCKED", "PUBLIC_PROGRAM", "HOST_ACTIVE_BOOKING");
        assertThat(blockedReasons()).containsExactlyInAnyOrder("PUBLIC_PROGRAM", "HOST_ACTIVE_BOOKING");

        expectOk(unpublish(host, program));
        expectBlocked(withdraw(host), "MEMBER_WITHDRAWAL_BLOCKED", "HOST_ACTIVE_BOOKING");
        expectBlocked(resign(host), "HOST_RESIGN_BLOCKED", "HOST_ACTIVE_BOOKING");

        setBookingStatus(booking, "CANCELLED_BY_HOST");
        assertThat(blockedReasons()).isEmpty();
        expectNull(resign(host));
        expectOk(withdraw(host));
    }

    @Test
    void 해당하는_이유를_모두_알린다() throws Exception {
        App other = approvedHost("b@example.com", "나무와손");
        long others = created(other, titleOnly());
        confirmedBooking(EMAIL, newSchedule(others, DAY), 1);

        expectBlocked(withdraw(host), "MEMBER_WITHDRAWAL_BLOCKED", "ACTIVE_BOOKING", "PUBLIC_PROGRAM",
                "HOST_ACTIVE_BOOKING");
        // 손님으로 한 예약은 그만두기를 막지 않음
        expectBlocked(resign(host), "HOST_RESIGN_BLOCKED", "PUBLIC_PROGRAM", "HOST_ACTIVE_BOOKING");
    }

    private List<String> blockedReasons() throws Exception {
        return texts(expectOk(host.get(RESIGNATION)).get("blockedReasons"));
    }

    private void expectBlocked(HttpResponse<String> response, String code, String... reasons) {
        assertThat(texts(expectError(response, 422, code).at("/details/reasons")))
                .containsExactlyInAnyOrder(reasons);
    }

    private static List<String> texts(JsonNode values) {
        return values.valueStream().map(JsonNode::asString).toList();
    }
}
