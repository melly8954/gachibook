package com.gachibook.notification.stream;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.support.EventStream;
import com.gachibook.support.EventStream.Event;
import com.gachibook.support.NotificationApiTestBase;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;

/** 화면을 보는 회원에게 바로 알리기 (009 FR-006, notification-api 2장, research R9) */
@ExtendWith(OutputCaptureExtension.class)
class NotificationStreamTest extends NotificationApiTestBase {

    @Autowired
    NotificationStreams streams;

    private final List<EventStream> opened = new ArrayList<>();
    private App host;
    private App guest;
    private long program;

    @BeforeEach
    void data() throws Exception {
        host = host();
        guest = loggedIn(GUEST);
        program = published(host, singleForm(ConfirmMode.APPROVAL));
        clearNotifications();
    }

    @AfterEach
    void closeAll() {
        opened.forEach(EventStream::close);
    }

    private EventStream connect(App app, String path) throws Exception {
        EventStream stream = new EventStream(open(path,
                request -> request.header("Authorization", "Bearer " + app.accessToken())));
        opened.add(stream);
        assertThat(stream.response().statusCode()).isEqualTo(200);
        return stream;
    }

    private EventStream connect(Web web) throws Exception {
        EventStream stream = new EventStream(open(STREAM,
                request -> request.header("Cookie", "gb_member_access=" + web.cookie("gb_member_access"))));
        opened.add(stream);
        assertThat(stream.response().statusCode()).isEqualTo(200);
        return stream;
    }

    private JsonNode expect(EventStream stream, String name) throws Exception {
        Event event = stream.take();
        assertThat(event.name()).isEqualTo(name);
        return event.data().isBlank() ? null : mapper.readTree(event.data());
    }

    private void expectCount(EventStream stream, int count) throws Exception {
        assertThat(expect(stream, "connected").get("count").asInt()).isEqualTo(count);
    }

    private long confirmOne() throws Exception {
        long id = requestedBooking(GUEST, newSchedule(program, DAY), 1);
        expectOk(process(host, id, "confirmation"));
        return id;
    }

    private List<Instant> lastUsed(String email) {
        return jdbc.sql("""
                select s.last_used_at from member_session s join member m on m.id = s.member_id
                 where m.email = :email""").param("email", email).query(Timestamp.class).list().stream()
                .map(Timestamp::toInstant).toList();
    }

    @Test
    void 연결하면_안_읽은_수가_오고_확정하면_알림이_바로_온다() throws Exception {
        newNotification(memberId(GUEST), "CUSTOMER", null);
        EventStream stream = connect(guest, STREAM);
        assertThat(stream.response().headers().firstValue("Content-Type").orElse("")).startsWith("text/event-stream");
        assertThat(stream.response().headers().allValues("Cache-Control")).containsExactly("no-cache, no-transform");
        expectCount(stream, 1);

        long id = confirmOne();
        JsonNode event = expect(stream, "notification");
        assertThat(event.propertyNames()).containsExactlyInAnyOrder("id", "kind", "message", "detail", "targetPath",
                "read", "createdAt", "count");
        assertThat(event.get("kind").asString()).isEqualTo("BOOKING_CONFIRMED");
        assertThat(event.get("targetPath").asString()).isEqualTo("/bookings/" + id);
        assertThat(event.get("count").asInt()).isEqualTo(2);
        JsonNode first = expectOk(guest.get(NOTIFICATIONS)).at("/items/0");
        assertThat(event.get("id")).isEqualTo(first.get("id"));
        assertThat(event.get("createdAt")).isEqualTo(first.get("createdAt"));
    }

    @Test
    void 두_알림함과_다른_회원의_알림이_섞이지_않는다() throws Exception {
        EventStream customer = connect(host, STREAM);
        EventStream hosted = connect(host, HOST_STREAM);
        EventStream other = connect(guest, STREAM);
        expectCount(customer, 0);
        expectCount(hosted, 0);
        expectCount(other, 0);

        expectCreated(request(guest, newSchedule(program, DAY).getId(), 1));
        assertThat(expect(hosted, "notification").get("kind").asString()).isEqualTo("BOOKING_REQUESTED");
        customer.expectNothing();
        other.expectNothing();
    }

    @Test
    void 열어_둔_화면_모두에_온다() throws Exception {
        EventStream first = connect(guest, STREAM);
        EventStream second = connect(guest, STREAM);
        expectCount(first, 0);
        expectCount(second, 0);
        confirmOne();

        expect(first, "notification");
        expect(second, "notification");
    }

    @Test
    void 보낼_것이_없어도_빈_줄을_보낸다() throws Exception {
        EventStream stream = connect(guest, STREAM);
        expectCount(stream, 0);
        streams.keepAlive();

        assertThat(stream.take().name()).isEmpty();
    }

    @Test
    void 로그아웃하면_closed를_받고_끊긴다() throws Exception {
        App other = again(GUEST);
        EventStream stream = connect(guest, STREAM);
        EventStream kept = connect(other, STREAM);
        expectCount(stream, 0);
        expectCount(kept, 0);
        expectOk(guest.logout());
        streams.closeEnded();

        expect(stream, "closed");
        assertThat(stream.take()).isEqualTo(EventStream.END);
        kept.expectNothing();
    }

    @Test
    void 연결만_두면_로그인이_연장되지_않는다() throws Exception {
        Web web = browser(GUEST, false);
        List<Instant> used = lastUsed(GUEST);
        time.advance(Duration.ofHours(2));
        expectOk(web.post(AUTH + "refresh", "{\"background\":true}"));
        EventStream stream = connect(web);
        expectCount(stream, 0);
        assertThat(lastUsed(GUEST)).containsExactlyInAnyOrderElementsOf(used);

        time.advance(Duration.ofHours(22).minusSeconds(1));
        streams.closeEnded();
        stream.expectNothing();
        time.advance(Duration.ofSeconds(1));
        streams.closeEnded();
        expect(stream, "closed");
    }

    @Test
    void 열한_번째_연결은_가장_오래된_것을_끊는다() throws Exception {
        List<EventStream> all = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            EventStream stream = connect(guest, STREAM);
            expectCount(stream, 0);
            all.add(stream);
        }

        // 로그인이 끝난 것이 아니므로 closed 없이 끊음
        assertThat(all.getFirst().take()).isEqualTo(EventStream.END);
        confirmOne();
        for (EventStream stream : all.subList(1, 11)) {
            expect(stream, "notification");
        }
    }

    @Test
    void 끊긴_연결이_있어도_확정과_다른_연결에_영향이_없다(CapturedOutput output) throws Exception {
        EventStream broken = connect(guest, STREAM);
        EventStream alive = connect(guest, STREAM);
        expectCount(broken, 0);
        expectCount(alive, 0);
        broken.close();
        for (int i = 0; i < 3; i++) {
            confirmOne();
            expect(alive, "notification");
            streams.keepAlive();
            assertThat(alive.take().name()).isEmpty();
        }

        assertThat(kindsOf(GUEST)).hasSize(3);
        assertThat(output.getAll()).doesNotContain("처리하지 못한");
    }

    @Test
    void 로그인하지_않았거나_호스트가_아니면_공통_오류로_답한다() throws Exception {
        for (String path : List.of(STREAM, HOST_STREAM)) {
            expectError(get(path), 401, "UNAUTHENTICATED");
        }
        expectError(guest.get(HOST_STREAM), 403, "FORBIDDEN");
        setHostStatus(EMAIL, "SUSPENDED");
        expectCount(connect(host, HOST_STREAM), 0);
    }

    // 테스트 도구가 쓰지 않는 서버를 멈춰 두었다가 다시 시작함
    @Test
    void 멈추면_연결을_끊고_다시_시작하면_새_연결에_보낸다() throws Exception {
        EventStream stopped = connect(guest, STREAM);
        expectCount(stopped, 0);
        streams.stop();
        assertThat(stopped.take()).isEqualTo(EventStream.END);
        streams.start();

        EventStream stream = connect(guest, STREAM);
        expectCount(stream, 0);
        confirmOne();
        expect(stream, "notification");
    }

    @Test
    void 되돌린_사건은_오지_않는다() throws Exception {
        EventStream stream = connect(guest, STREAM);
        expectCount(stream, 0);
        long id = requestedBooking(GUEST, newSchedule(program, DAY), 1);
        expectError(process(guest, id, "confirmation"), 403, "FORBIDDEN");

        stream.expectNothing();
    }
}
