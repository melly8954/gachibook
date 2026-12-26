package com.gachibook.booking.guest;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import com.gachibook.support.ConcurrentRequests;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;

/** 신청과 취소가 겹치는 상황 (008 FR-009, research R1) */
class BookingCancelConcurrencyTest extends BookingApiTestBase {

    @Test
    void 찬_일정에_취소와_신청이_겹쳐도_정원을_넘지_않는다() throws Exception {
        ProgramSchedule schedule = newSchedule(published(host(), singleForm(ConfirmMode.AUTO)), DAY.multipliedBy(10));
        List<Callable<HttpResponse<String>>> requests = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            App leaving = loggedIn("leaving" + i + "@example.com");
            long id = confirmedBooking("leaving" + i + "@example.com", schedule, 2);
            App coming = loggedIn("coming" + i + "@example.com");
            requests.add(() -> cancel(leaving, id, Map.of()));
            requests.add(() -> request(coming, schedule.getId(), 2));
        }

        List<HttpResponse<String>> responses = ConcurrentRequests.together(requests);

        int accepted = 0;
        for (int i = 0; i < responses.size(); i++) {
            if (i % 2 == 0) {
                expectOk(responses.get(i));
            } else if (responses.get(i).statusCode() == 201) {
                accepted++;
            } else {
                expectError(responses.get(i), 422, "BOOKING_CAPACITY_EXCEEDED");
            }
        }
        assertThat(takenSeats(schedule.getId())).isEqualTo(accepted * 2).isLessThanOrEqualTo(10);
        // 취소가 끝나면 자리가 바로 풀린다
        expectCreated(request(loggedIn(GUEST), schedule.getId(), accepted == 5 ? 1 : 2), accepted);
    }

    // 다섯 명이 모두 들어왔으면 정원이 다시 차 거절된다
    private void expectCreated(HttpResponse<String> response, int accepted) {
        if (accepted == 5) {
            expectError(response, 422, "BOOKING_CAPACITY_EXCEEDED");
        } else {
            expectCreated(response);
        }
    }
}
