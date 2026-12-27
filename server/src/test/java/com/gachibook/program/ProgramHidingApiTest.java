package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.booking.job.BookingScheduleJob;
import com.gachibook.common.security.Role;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

/** 운영자의 프로그램 비공개와 해제 (011 FR-001, research R1, R2) */
class ProgramHidingApiTest extends BookingApiTestBase {

    private static final String SEARCH = "/api/programs";

    @Autowired
    BookingScheduleJob job;

    private App host;
    private Staff staff;

    @BeforeEach
    void login() throws Exception {
        host = host();
        staff = staff(Role.OPERATIONS);
    }

    @Test
    void 비공개하면_손님에게_사라지고_신청과_공개가_거절된다() throws Exception {
        App guest = loggedIn(GUEST);
        long id = published(host, singleForm(ConfirmMode.AUTO));
        ProgramSchedule schedule = newSchedule(id, DAY.multipliedBy(5));
        newMember("b@example.com");
        long booked = confirmedBooking("b@example.com", schedule, 1);
        assertThat(expectOk(get(SEARCH)).get("items")).hasSize(1);

        expectNull(hide(staff, id, "  사진이 규정에 맞지 않음 "));

        assertThat(expectOk(get(SEARCH)).get("items")).isEmpty();
        expectError(get(SEARCH + "/" + id), 404, "PROGRAM_UNAVAILABLE");
        assertThat(expectError(request(guest, schedule.getId(), 1), 422, "BOOKING_UNAVAILABLE")
                .at("/details/reason").asString()).isEqualTo("PROGRAM_UNAVAILABLE");
        assertThat(bookingStatus(booked)).isEqualTo("CONFIRMED");
        assertThat(detail(host, id).get("status").asString()).isEqualTo("OPERATOR_HIDDEN");
        assertThat(expectError(publish(host, id), 422, "PROGRAM_OPERATOR_HIDDEN").at("/details/reason").asString())
                .isEqualTo("사진이 규정에 맞지 않음");
        assertThat(programValue(id, "status", String.class)).isEqualTo("PRIVATE");
    }

    @Test
    void 호스트가_비공개한_프로그램도_비공개한다() throws Exception {
        long id = published(host, fullForm());
        expectOk(unpublish(host, id));

        expectNull(hide(staff, id, "가".repeat(500)));

        expectError(publish(host, id), 422, "PROGRAM_OPERATOR_HIDDEN");
    }

    @Test
    void 비공개할_수_없는_상태와_사유는_거절한다() throws Exception {
        long draft = created(host, titleOnly());
        expectProcessed(hide(staff, draft, "사유"), "DRAFT");

        long id = published(host, fullForm());
        for (String reason : new String[] {null, "  ", "가".repeat(501)}) {
            expectInvalid(hide(staff, id, reason), "reason");
        }
        assertThat(programValue(id, "status", String.class)).isEqualTo("PUBLIC");
        expectNull(hide(staff, id, "처음 사유"));
        expectProcessed(hide(staff, id, "다른 사유"), "OPERATOR_HIDDEN");
        assertThat(programValue(id, "operator_hidden_reason", String.class)).isEqualTo("처음 사유");

        // 삭제 여부를 저장된 상태보다 먼저 확인
        expectNull(delete(host, id));
        expectProcessed(hide(staff, id, "사유"), "DELETED");
        expectProcessed(releaseHiding(staff, id), "DELETED");
        expectError(hide(staff, 0, "사유"), 404, "NOT_FOUND");
        expectError(releaseHiding(staff, 0), 404, "NOT_FOUND");
    }

    @Test
    void 해제하면_비공개로_남고_호스트가_다시_공개한다() throws Exception {
        long id = published(host, fullForm());
        expectProcessed(releaseHiding(staff, id), "PUBLIC");
        expectNull(hide(staff, id, "사유"));

        expectNull(releaseHiding(staff, id));

        assertThat(detail(host, id).get("status").asString()).isEqualTo("PRIVATE");
        assertThat(detail(host, id).get("operatorHiddenReason").isNull()).isTrue();
        expectProcessed(releaseHiding(staff, id), "PRIVATE");
        expectOk(publish(host, id));
    }

    // 011 research R2: 비공개는 새 신청만 막음
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void 이미_들어온_예약은_비공개_중에도_해제_뒤에도_처리한다(boolean released) throws Exception {
        App guest = loggedIn(GUEST);
        long id = published(host, singleForm(ConfirmMode.APPROVAL));
        ProgramSchedule schedule = newSchedule(id, DAY.multipliedBy(10));
        ProgramSchedule soon = newSchedule(id, DAY);
        ProgramSchedule cancelled = newSchedule(id, DAY.multipliedBy(9));
        for (String email : List.of("b@example.com", "c@example.com", "d@example.com")) {
            newMember(email);
        }
        long confirmed = requestedBooking(GUEST, schedule, 3);
        long bulk = requestedBooking("b@example.com", schedule, 1);
        long rejected = requestedBooking("c@example.com", schedule, 1);
        long byHost = requestedBooking("d@example.com", schedule, 1);
        long expired = requestedBooking("b@example.com", soon, 1);
        long bySchedule = requestedBooking("b@example.com", cancelled, 1);

        expectNull(hide(staff, id, "사유"));
        if (released) {
            expectNull(releaseHiding(staff, id));
        }

        expectOk(process(host, confirmed, "confirmation"));
        expectOk(host.post(HOST_BOOKINGS + "/confirmations", body(Map.of("bookingIds", List.of(bulk)))));
        assertThat(bookingStatus(bulk)).isEqualTo("CONFIRMED");
        expectOk(process(host, rejected, "rejection", "사정"));
        expectOk(process(host, byHost, "cancellation", "사정"));
        expectOk(reduce(guest, confirmed, 2, bookingValue(confirmed, "version", Long.class)));
        expectOk(cancel(guest, confirmed, Map.of()));
        expectOk(cancelSchedule(host, id, cancelled.getId(), "사정", 0));
        assertThat(bookingStatus(bySchedule)).isEqualTo("CANCELLED_BY_HOST");
        time.advance(DAY.plus(Duration.ofSeconds(1)));
        job.run();
        assertThat(bookingStatus(expired)).isEqualTo("REJECTED");
    }

    private void expectProcessed(HttpResponse<String> response, String status) {
        assertThat(expectError(response, 409, "ALREADY_PROCESSED").at("/details/currentStatus").asString())
                .isEqualTo(status);
    }
}
