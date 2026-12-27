package com.gachibook.booking.link;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import com.gachibook.support.ConcurrentRequests;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import tools.jackson.databind.JsonNode;

/** 예약과 다른 처리가 겹치는 상황 (008 FR-002, research R2). 어느 쪽이 먼저 끝나도 결과가 맞고 교착이 없다 */
class BookingRaceTest extends BookingApiTestBase {

    private static final int TIMES = 3;

    private App host;
    private App guest;
    private long program;
    private ProgramSchedule schedule;

    @BeforeEach
    void data() throws Exception {
        host = host();
        guest = loggedIn(GUEST);
        program = published(host, singleForm(ConfirmMode.AUTO));
        schedule = newSchedule(program, DAY.multipliedBy(10));
    }

    @RepeatedTest(TIMES)
    void 신청과_정원_줄이기() throws Exception {
        var results = race(() -> changeCapacity(host, program, schedule.getId(), 2, 0), 3);

        if (accepted(results)) {
            expectInvalid(results.getLast(), "capacity");
        } else {
            expectError(results.getFirst(), 422, "BOOKING_CAPACITY_EXCEEDED");
            expectOk(results.getLast());
        }
    }

    @RepeatedTest(TIMES)
    void 신청과_일정_취소() throws Exception {
        var results = race(() -> cancelSchedule(host, program, schedule.getId(), "사정", 0), 1);

        expectOk(results.getLast());
        if (!accepted(results)) {
            expectUnavailable(results.getFirst(), "SCHEDULE_CANCELLED");
        }
        assertThat(takenSeats(schedule.getId())).isZero();
    }

    @RepeatedTest(TIMES)
    void 신청과_비공개() throws Exception {
        var results = race(() -> unpublish(host, program), 1);

        expectOk(results.getLast());
        if (!accepted(results)) {
            expectUnavailable(results.getFirst(), "PROGRAM_UNAVAILABLE");
        }
    }

    @RepeatedTest(TIMES)
    void 신청과_손님의_탈퇴() throws Exception {
        var results = race(() -> withdraw(guest), 1);

        if (accepted(results)) {
            assertThat(reasons(expectError(results.getLast(), 422, "MEMBER_WITHDRAWAL_BLOCKED")))
                    .containsExactly("ACTIVE_BOOKING");
        } else {
            expectError(results.getFirst(), 401, "UNAUTHENTICATED");
            expectOk(results.getLast());
        }
    }

    // 공개 프로그램이 있으면 떠날 수 없으므로 비공개로 바꾼 뒤 이어서 떠남
    @RepeatedTest(TIMES)
    void 신청과_호스트의_탈퇴() throws Exception {
        var results = race(() -> {
            expectOk(unpublish(host, program));
            return withdraw(host);
        }, 1);

        expectLeft(results, "MEMBER_WITHDRAWAL_BLOCKED");
    }

    @RepeatedTest(TIMES)
    void 신청과_그만두기() throws Exception {
        var results = race(() -> {
            expectOk(unpublish(host, program));
            return resign(host);
        }, 1);

        expectLeft(results, "HOST_RESIGN_BLOCKED");
    }

    @RepeatedTest(TIMES)
    void 신청과_정지() throws Exception {
        Staff staff = staff(Role.OPERATIONS);
        long hostId = memberId(EMAIL);
        var results = race(() -> suspend(staff, hostId, "사유"), 1);

        expectNull(results.getLast());
        if (!accepted(results)) {
            expectUnavailable(results.getFirst(), "PROGRAM_UNAVAILABLE");
        }
        assertThat(programValue(program, "status", String.class)).isEqualTo("PRIVATE");
    }

    @RepeatedTest(TIMES)
    void 확정과_일정_취소() throws Exception {
        long first = requestedBooking(GUEST, schedule, 1);
        newMember("b@example.com");
        long second = requestedBooking("b@example.com", schedule, 1);

        var results = ConcurrentRequests.together(List.<Callable<HttpResponse<String>>>of(
                () -> process(host, second, "confirmation"),
                () -> cancelSchedule(host, program, schedule.getId(), "사정", 0),
                () -> cancel(guest, first, Map.of())));

        assertThat(results.getFirst().statusCode()).isIn(200, 409);
        expectOk(results.get(1));
        assertThat(results.getLast().statusCode()).isIn(200, 409);
        assertThat(bookingStatus(second)).isEqualTo("CANCELLED_BY_HOST");
        assertThat(bookingStatus(first)).startsWith("CANCELLED_BY_");
    }

    private void expectLeft(List<HttpResponse<String>> results, String blockedCode) {
        if (accepted(results)) {
            assertThat(reasons(expectError(results.getLast(), 422, blockedCode)))
                    .containsExactly("HOST_ACTIVE_BOOKING");
        } else {
            expectUnavailable(results.getFirst(), "PROGRAM_UNAVAILABLE");
            assertThat(results.getLast().statusCode()).isEqualTo(200);
        }
    }

    /** 신청의 응답이 먼저다 */
    private List<HttpResponse<String>> race(Callable<HttpResponse<String>> other, int people) throws Exception {
        return ConcurrentRequests.together(List.of(() -> request(guest, schedule.getId(), people), other));
    }

    private static boolean accepted(List<HttpResponse<String>> results) {
        return results.getFirst().statusCode() == 201;
    }

    private void expectUnavailable(HttpResponse<String> response, String reason) {
        assertThat(expectError(response, 422, "BOOKING_UNAVAILABLE").at("/details/reason").asString())
                .isEqualTo(reason);
        assertThat(count("booking")).isZero();
    }

    private static List<String> reasons(JsonNode error) {
        return error.at("/details/reasons").valueStream().map(JsonNode::asString).toList();
    }
}
