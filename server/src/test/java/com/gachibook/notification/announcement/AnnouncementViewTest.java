package com.gachibook.notification.announcement;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.AnnouncementApiTestBase;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 안내가 보이는 범위 (009 FR-007, research R12) */
class AnnouncementViewTest extends AnnouncementApiTestBase {

    private static final String OTHER = "b@example.com";

    private App host;
    private App guest;
    private long program;
    private ProgramSchedule schedule;

    @BeforeEach
    void data() throws Exception {
        host = host();
        guest = loggedIn(GUEST);
        newMember(OTHER);
        program = published(host, singleForm(ConfirmMode.APPROVAL));
        schedule = newSchedule(program, DAY.multipliedBy(10));
    }

    private void send(String content) throws Exception {
        time.advance(Duration.ofMinutes(1));
        assertThat(announce(host, program, schedule.getId(), content).statusCode()).isEqualTo(201);
        time.advance(Duration.ofMinutes(1));
    }

    private List<String> seenBy(App app, long booking) throws Exception {
        return contentsOf(booking(app, booking).get("announcements"));
    }

    private JsonNode row(String tab) throws Exception {
        return expectOk(host.get(schedulesOf(program) + "?tab=" + tab)).get("items").get(0);
    }

    @Test
    void 예약하기_전에_보낸_안내도_최신순으로_보인다() throws Exception {
        confirmedBooking(OTHER, schedule, 1);
        send("첫째");
        long mine = requestedBooking(GUEST, schedule, 1);
        assertThat(seenBy(guest, mine)).containsExactly("첫째");
        send("둘째");
        JsonNode seen = booking(guest, mine).get("announcements");
        assertThat(contentsOf(seen)).containsExactly("둘째", "첫째");
        assertThat(seen.get(0).propertyNames()).containsExactlyInAnyOrder("id", "content", "sentAt");
    }

    @Test
    void 취소하거나_거절된_예약에는_그_전에_보낸_것만_보인다() throws Exception {
        confirmedBooking(OTHER, schedule, 1);
        long cancelled = requestedBooking(GUEST, schedule, 1);
        send("취소 전");
        expectOk(cancel(guest, cancelled, Map.of("reasonCode", "PERSONAL")));
        send("취소 뒤");
        assertThat(seenBy(guest, cancelled)).containsExactly("취소 전");

        long rejected = requestedBooking(GUEST, schedule, 1);
        time.advance(Duration.ofMinutes(1));
        expectOk(process(host, rejected, "rejection", "사정"));
        send("거절 뒤");
        assertThat(seenBy(guest, rejected)).containsExactly("취소 뒤", "취소 전");
    }

    @Test
    void 완료된_예약에는_모두_보이고_90일이_지나도_남는다() throws Exception {
        long id = confirmedBooking(GUEST, schedule, 1);
        send("안내");
        setBookingStatus(id, "COMPLETED");
        time.advance(Duration.ofDays(91));
        App later = again(GUEST);
        assertThat(seenBy(later, id)).containsExactly("안내");
        assertThat(expectOk(later.get(NOTIFICATIONS)).get("items")).isEmpty();
    }

    @Test
    void 일정에_보낸_수와_보낼_수_있는지가_보인다() throws Exception {
        assertThat(row("UPCOMING").get("announcementCount").asInt()).isZero();
        assertThat(row("UPCOMING").get("announceable").asBoolean()).isFalse();
        requestedBooking(GUEST, schedule, 1);
        assertThat(row("UPCOMING").get("announceable").asBoolean()).isTrue();
        for (int i = 0; i < 3; i++) {
            send("안내");
        }
        // 하루 횟수는 창에서 알리므로 넣지 않음
        for (JsonNode shown : List.of(row("UPCOMING"),
                expectOk(host.get(schedulesOf(program) + "/" + schedule.getId())),
                expectOk(changeCapacity(host, program, schedule.getId(), 9, schedule.getVersion())))) {
            assertThat(shown.get("announcementCount").asInt()).isEqualTo(3);
            assertThat(shown.get("announceable").asBoolean()).isTrue();
        }
        cancelSchedule(schedules.findById(schedule.getId()).orElseThrow());
        assertThat(row("CANCELLED").get("announcementCount").asInt()).isEqualTo(3);
        assertThat(row("CANCELLED").get("announceable").asBoolean()).isFalse();
    }
}
