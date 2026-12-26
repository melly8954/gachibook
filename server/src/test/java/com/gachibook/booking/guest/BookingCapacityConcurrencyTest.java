package com.gachibook.booking.guest;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import com.gachibook.support.ConcurrentRequests;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 동시에 몰린 신청 (008 FR-002, FR-003, SC-002) */
class BookingCapacityConcurrencyTest extends BookingApiTestBase {

    @Autowired
    BookingRequestService service;

    private ProgramSchedule schedule;

    @BeforeEach
    void data() throws Exception {
        schedule = newSchedule(published(host(), singleForm(ConfirmMode.AUTO)), DAY.multipliedBy(10));
    }

    @Test
    void 서른_명이_동시에_신청해도_정원을_넘지_않는다() throws Exception {
        List<Callable<ErrorCode>> requests = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            // 서른 번 로그인하면 오래 걸려 서비스를 바로 부름
            long guest = newMember("guest" + i + "@example.com").getId();
            BookingRequestForm form = new BookingRequestForm(schedule.getId(), i % 3 + 1, PRICE);
            requests.add(() -> {
                try {
                    service.request(guest, form);
                    return null;
                } catch (BusinessException e) {
                    return e.code();
                }
            });
        }

        List<ErrorCode> refused = ConcurrentRequests.together(requests).stream().filter(Objects::nonNull).toList();

        assertThat(refused).isNotEmpty().containsOnly(ErrorCode.BOOKING_CAPACITY_EXCEEDED);
        // 1명짜리 신청이 10건이라 남는 자리 없이 찬다
        assertThat(takenSeats(schedule.getId())).isEqualTo(10);
    }

    @Test
    void 한_자리에_두_명이_신청하면_하나만_된다() throws Exception {
        newMember("b@example.com");
        confirmedBooking("b@example.com", schedule, 9);
        App one = loggedIn("one@example.com");
        App two = loggedIn("two@example.com");

        assertThat(statuses(ConcurrentRequests.together(List.of(() -> request(one, schedule.getId(), 1),
                () -> request(two, schedule.getId(), 1))))).containsExactlyInAnyOrder(201, 422);
        assertThat(takenSeats(schedule.getId())).isEqualTo(10);
    }

    @Test
    void 같은_손님이_동시에_두_번_신청하면_하나만_생긴다() throws Exception {
        App guest = loggedIn(GUEST);

        List<HttpResponse<String>> responses = ConcurrentRequests.together(List.of(
                () -> request(guest, schedule.getId(), 1), () -> request(guest, schedule.getId(), 1)));

        assertThat(statuses(responses)).containsExactlyInAnyOrder(201, 422);
        HttpResponse<String> refused = responses.stream().filter(r -> r.statusCode() == 422).findFirst().orElseThrow();
        assertThat(expectError(refused, 422, "BOOKING_DUPLICATED").get("details").get("bookingId").asLong())
                .isEqualTo(jdbc.sql("select id from booking").query(Long.class).single());
    }

    private static List<Integer> statuses(List<HttpResponse<String>> responses) {
        return responses.stream().map(HttpResponse::statusCode).toList();
    }
}
