package com.gachibook.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.program.ConfirmMode;
import com.gachibook.support.BookingApiTestBase;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.function.UnaryOperator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** 예약 API의 권한 (008 시나리오 1-4, 001 SC-001). API를 더하면 아래 목록에도 더한다 */
class BookingAccessTest extends BookingApiTestBase {

    private record Api(String method, String path, String body) {
    }

    private static List<Api> guestApis() {
        return List.of(new Api("GET", BOOKING_FORM + "?scheduleId={scheduleId}", null),
                new Api("POST", BOOKINGS, "{\"scheduleId\":{scheduleId},\"people\":1,\"unitPrice\":30000}"),
                new Api("GET", BOOKINGS, null), new Api("GET", BOOKINGS + "/{id}", null),
                new Api("POST", BOOKINGS + "/{id}/cancellation", "{}"),
                new Api("PUT", BOOKINGS + "/{id}/people", "{\"people\":1,\"version\":0}"));
    }

    private static List<Api> hostApis() {
        String reason = "{\"reason\":\"사정\"}";
        return List.of(new Api("GET", HOST_BOOKINGS, null), new Api("GET", HOST_BOOKINGS + "/pending-count", null),
                new Api("GET", HOST_BOOKINGS + "/filter-options", null), new Api("GET", HOST_BOOKINGS + "/{id}", null),
                new Api("POST", HOST_BOOKINGS + "/confirmations", "{\"bookingIds\":[{id}]}"),
                new Api("POST", HOST_BOOKINGS + "/{id}/confirmation", "{}"),
                new Api("POST", HOST_BOOKINGS + "/{id}/rejection", reason),
                new Api("POST", HOST_BOOKINGS + "/{id}/cancellation", reason),
                new Api("POST", HOST_BOOKINGS + "/{id}/no-show", "{}"),
                new Api("POST", HOST_BOOKINGS + "/{id}/no-show-withdrawal", "{}"));
    }

    @ParameterizedTest
    @MethodSource("guestApis")
    void 손님_API는_회원만_쓸_수_있다(Api api) throws Exception {
        long scheduleId = newSchedule(published(host(), singleForm(ConfirmMode.AUTO)), DAY.multipliedBy(5)).getId();
        newMember(GUEST);
        long id = confirmedBooking(GUEST, schedules.findById(scheduleId).orElseThrow(), 2);

        expectError(call(api, id, scheduleId, request -> request), 401, "UNAUTHENTICATED");
        expectError(call(api, id, scheduleId, operatorCookie()), 401, "UNAUTHENTICATED");
        assertThat(count("booking")).isEqualTo(1);
        assertThat(historyOf(id)).hasSize(1);
    }

    @ParameterizedTest
    @MethodSource("hostApis")
    void 호스트_API는_호스트만_쓸_수_있다(Api api) throws Exception {
        long scheduleId = newSchedule(published(host(), singleForm(ConfirmMode.AUTO)), DAY.multipliedBy(5)).getId();
        App guest = loggedIn(GUEST);
        long id = requestedBooking(GUEST, schedules.findById(scheduleId).orElseThrow(), 2);

        expectError(call(api, id, scheduleId, request -> request), 401, "UNAUTHENTICATED");
        expectError(call(api, id, scheduleId, operatorCookie()), 401, "UNAUTHENTICATED");
        // 자기가 신청한 예약이어도 호스트의 API로는 볼 수 없다
        expectError(call(api, id, scheduleId, request -> request.header("Authorization",
                "Bearer " + guest.accessToken())), 403, "FORBIDDEN");
        assertThat(historyOf(id)).hasSize(1);
    }

    private UnaryOperator<HttpRequest.Builder> operatorCookie() {
        String token = staff(Role.SUPER_ADMIN).cookie("gb_operator_access");
        return request -> request.header("Cookie", "gb_operator_access=" + token);
    }

    private HttpResponse<String> call(Api api, long id, long scheduleId, UnaryOperator<HttpRequest.Builder> login)
            throws Exception {
        String path = fill(api.path(), id, scheduleId);
        return api.body() == null ? send(api.method(), path, login)
                : sendJson(api.method(), path, login, fill(api.body(), id, scheduleId));
    }

    private static String fill(String text, long id, long scheduleId) {
        return text.replace("{id}", Long.toString(id)).replace("{scheduleId}", Long.toString(scheduleId));
    }
}
