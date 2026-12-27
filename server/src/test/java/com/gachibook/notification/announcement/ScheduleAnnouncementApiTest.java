package com.gachibook.notification.announcement;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.AnnouncementApiTestBase;
import com.gachibook.support.ConcurrentRequests;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 일정 안내 보내기 (009 FR-007, research R12, notification-api 5·6장) */
class ScheduleAnnouncementApiTest extends AnnouncementApiTestBase {

    private static final String OTHER = "b@example.com";
    private static final String CLOSED = "ANNOUNCEMENT_SCHEDULE_CLOSED";
    private static final String LIMIT = "ANNOUNCEMENT_LIMIT_EXCEEDED";
    private static final String NO_RECIPIENT = "ANNOUNCEMENT_NO_RECIPIENT";

    private App host;
    private long program;
    private ProgramSchedule schedule;

    // 한국 시각 2099-03-02 12:00. 자정까지 12시간이 남음
    @BeforeEach
    void data() throws Exception {
        time.setTo(Instant.parse("2099-03-02T03:00:00Z"));
        host = host();
        newMember(GUEST);
        newMember(OTHER);
        program = published(host, singleForm(ConfirmMode.APPROVAL));
        schedule = newSchedule(program, DAY.multipliedBy(10));
        clearNotifications();
    }

    private HttpResponse<String> send(String content) throws Exception {
        return announce(host, program, schedule.getId(), content);
    }

    private JsonNode sent(HttpResponse<String> response) {
        return expectCreated(response);
    }

    @Test
    void 신청됨과_확정됨_손님_모두에게_보낸다() throws Exception {
        long requested = requestedBooking(GUEST, schedule, 2);
        long confirmed = confirmedBooking(OTHER, schedule, 1);
        JsonNode result = sent(send("  주차가 어려워요.\n걸어서 와 주세요. "));

        assertThat(result.get("recipientCount").asInt()).isEqualTo(2);
        assertThat(result.get("remainingToday").asInt()).isEqualTo(2);
        assertThat(result.get("sendable").asBoolean()).isTrue();
        JsonNode item = result.get("items").get(0);
        assertThat(item.get("content").asString()).isEqualTo("주차가 어려워요.\n걸어서 와 주세요.");
        assertThat(item.get("recipientCount").asInt()).isEqualTo(2);
        assertThat(OffsetDateTime.parse(item.get("sentAt").asString()).toInstant())
                .isEqualTo(time.instant());
        Map.of(GUEST, requested, OTHER, confirmed).forEach((email, booking) ->
            assertThat(notificationsOf(email)).singleElement().satisfies(saved -> {
                assertThat(saved.inbox()).isEqualTo("CUSTOMER");
                assertThat(saved.kind()).isEqualTo("SCHEDULE_ANNOUNCEMENT");
                assertThat(saved.message()).endsWith("의 호스트가 안내를 보냈어요.").doesNotContain("흙과손");
                assertThat(saved.detail()).isEqualTo("주차가 어려워요.\n걸어서 와 주세요.");
                assertThat(saved.targetPath()).isEqualTo("/bookings/" + booking);
                assertThat(saved.pushStatus()).isEqualTo("WAITING");
            }));
        assertThat(notificationsOf(EMAIL)).isEmpty();
    }

    @Test
    void 글은_공백을_빼고_1자부터_500자까지다() throws Exception {
        requestedBooking(GUEST, schedule, 1);
        expectInvalid(send(""), "content");
        expectInvalid(send(" \n "), "content");
        expectInvalid(send("가".repeat(501)), "content");
        expectInvalid(host.post(announcementsOf(program, schedule.getId()), "{}"), "content");
        assertThat(count("schedule_announcement")).isZero();
        sent(send("가"));
        // 이모지도 한 글자로 셈
        sent(send("😀".repeat(500)));
    }

    @Test
    void 하루에_세_번까지고_자정이_지나면_다시_보낸다() throws Exception {
        requestedBooking(GUEST, schedule, 1);
        sent(send("첫째"));
        time.advance(Duration.ofHours(1));
        host = again(EMAIL);
        sent(send("둘째"));
        time.setTo(Instant.parse("2099-03-02T14:59:59Z"));
        host = again(EMAIL);
        JsonNode last = sent(send("셋째"));
        assertThat(last.get("remainingToday").asInt()).isZero();
        assertThat(last.get("sendable").asBoolean()).isFalse();
        assertThat(contentsOf(last.get("items"))).containsExactly("셋째", "둘째", "첫째");
        assertThat(expectError(send("넷째"), 422, LIMIT).get("message").asString()).contains("내일");
        assertThat(notificationsOf(GUEST)).hasSize(3);

        time.advance(Duration.ofSeconds(1));
        assertThat(announcements(host, program, schedule.getId()).get("remainingToday").asInt()).isEqualTo(3);
        sent(send("넷째"));
    }

    @Test
    void 횟수는_일정마다_따로_센다() throws Exception {
        ProgramSchedule another = newSchedule(program, DAY.multipliedBy(12));
        requestedBooking(GUEST, schedule, 1);
        requestedBooking(GUEST, another, 1);
        for (int i = 0; i < 3; i++) {
            sent(send("안내"));
        }
        sent(announce(host, program, another.getId(), "안내"));
    }

    @Test
    void 받을_손님이_없으면_거절하고_횟수에_넣지_않는다() throws Exception {
        long booking = requestedBooking(GUEST, schedule, 1);
        setBookingStatus(booking, "CANCELLED_BY_GUEST");
        expectError(send("안내"), 422, NO_RECIPIENT);
        JsonNode now = announcements(host, program, schedule.getId());
        assertThat(now.get("remainingToday").asInt()).isEqualTo(3);
        assertThat(now.get("recipientCount").asInt()).isZero();
        assertThat(now.get("sendable").asBoolean()).isFalse();
        assertThat(count("notification")).isZero();
    }

    // 마지막 회차가 끝나는 시각은 시작 2시간 30분 뒤. 완료로 바꾸는 작업이 아직 돌지 않은 상태로 확인
    @Test
    void 마지막_회차가_끝나기_전까지_보낸다() throws Exception {
        confirmedBooking(GUEST, schedule, 1);
        time.setTo(schedule.getLastStartAt().plus(Duration.ofMinutes(150)).minusSeconds(1));
        host = again(EMAIL);
        sent(send("안내"));
        time.advance(Duration.ofSeconds(1));
        expectError(send("안내"), 422, CLOSED);
        assertThat(announcements(host, program, schedule.getId()).get("sendable").asBoolean()).isFalse();
    }

    @Test
    void 여러_조건에_걸리면_취소와_횟수와_손님_순으로_답한다() throws Exception {
        long booking = requestedBooking(GUEST, schedule, 1);
        for (int i = 0; i < 3; i++) {
            sent(send("안내"));
        }
        setBookingStatus(booking, "CANCELLED_BY_GUEST");
        expectError(send("안내"), 422, LIMIT);
        cancelSchedule(schedule);
        expectError(send("안내"), 422, CLOSED);
        // 지난 안내는 취소한 뒤에도 본다
        assertThat(announcements(host, program, schedule.getId()).get("items")).hasSize(3);
    }

    @Test
    void 남의_일정과_없는_일정은_404다() throws Exception {
        requestedBooking(GUEST, schedule, 1);
        App other = approvedHost("other-host@example.com", "나무와손");
        long otherProgram = created(other, titleOnly());
        long mine = created(host, titleOnly());
        expectError(announce(host, mine, schedule.getId(), "안내"), 404, "NOT_FOUND");
        expectError(host.get(announcementsOf(mine, schedule.getId())), 404, "NOT_FOUND");
        for (String path : List.of(announcementsOf(program, schedule.getId()),
                announcementsOf(otherProgram, schedule.getId()), announcementsOf(otherProgram, 0))) {
            expectError(other.get(path), 404, "NOT_FOUND");
            expectError(other.post(path, "{\"content\":\"안내\"}"), 404, "NOT_FOUND");
        }
        assertThat(count("schedule_announcement")).isZero();
    }

    @Test
    void 정지_중에도_보낸다() throws Exception {
        requestedBooking(GUEST, schedule, 1);
        setHostStatus(EMAIL, "SUSPENDED");
        sent(send("안내"));
    }

    @RepeatedTest(3)
    void 동시에_네_번_보내면_한_번은_거절한다() throws Exception {
        requestedBooking(GUEST, schedule, 1);
        Callable<Integer> request = () -> send("안내").statusCode();
        assertThat(ConcurrentRequests.together(List.of(request, request, request, request)))
                .containsExactlyInAnyOrder(201, 201, 201, 422);
        assertThat(notificationsOf(GUEST)).hasSize(3);
        assertThat(count("schedule_announcement")).isEqualTo(3);
    }

    @RepeatedTest(3)
    void 정지와_동시에_보내도_교착이_없다() throws Exception {
        requestedBooking(GUEST, schedule, 1);
        Staff operator = staff(Role.OPERATIONS);
        long hostId = memberId(EMAIL);
        assertThat(ConcurrentRequests.together(List.<Callable<Integer>>of(() -> send("안내").statusCode(),
                () -> suspend(operator, hostId, "문의에 답하지 않음").statusCode()))).containsExactly(201, 200);
    }

    // 취소가 먼저면 보내기가 거절되고, 보내기가 먼저면 취소된 손님도 안내를 받음
    @RepeatedTest(3)
    void 일정_취소와_동시에_보내도_교착이_없다() throws Exception {
        requestedBooking(GUEST, schedule, 1);
        requestedBooking(OTHER, schedule, 1);
        List<Integer> results = ConcurrentRequests.together(List.<Callable<Integer>>of(() -> send("안내").statusCode(),
                () -> cancelSchedule(host, program, schedule.getId(), "사정", schedule.getVersion()).statusCode()));
        assertThat(results.get(0)).isIn(201, 422);
        assertThat(results.get(1)).isEqualTo(200);
        assertThat(notificationsOf(GUEST)).hasSize(results.get(0) == 201 ? 2 : 1);
    }
}
