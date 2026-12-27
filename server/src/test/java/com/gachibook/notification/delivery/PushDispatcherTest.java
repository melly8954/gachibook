package com.gachibook.notification.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.push.PushContent;
import com.gachibook.common.push.PushResult;
import com.gachibook.program.ConfirmMode;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.FakePushSender.Sent;
import com.gachibook.support.NotificationApiTestBase;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** 푸시의 발송, 다시 보내기, 없어진 기기 (009 FR-002, 시나리오 5, research R6, R7) */
@ExtendWith(OutputCaptureExtension.class)
class PushDispatcherTest extends NotificationApiTestBase {

    private static final String TOKEN = token("one");
    private static final String ENDPOINT = endpoint("secret");

    private record Delivery(String status, int attempts, String ticketId) {
    }

    @Autowired
    PushDispatcher dispatcher;

    @Autowired
    PushQueue queue;

    @Autowired
    PushReceiptJob receipts;

    private long guestId;
    private Web web;

    @BeforeEach
    void data() throws Exception {
        newMember(GUEST);
        guestId = memberId(GUEST);
        expectOk(registerApp(again(GUEST), TOKEN));
        web = browser(GUEST, true);
    }

    private List<Sent> dispatch() {
        dispatcher.dispatch(PushRoute.APP);
        dispatcher.dispatch(PushRoute.WEB);
        return pushes.takeAll();
    }

    private Delivery delivery() {
        return jdbc.sql("select status, attempts, ticket_id from push_delivery").query(Delivery.class).single();
    }

    private List<Sent> dispatchAfter(Duration duration) {
        time.advance(duration);
        return dispatch();
    }

    @Test
    void 제목과_문구와_경로를_보낸다() {
        long plain = newNotification(guestId, "CUSTOMER", null);
        long detailed = newNotification(guestId, "CUSTOMER", "재료가 떨어졌어요.");

        assertThat(dispatch()).containsExactly(
                new Sent(TOKEN, new PushContent(plain, "예약 확정", "예약이 확정됐어요.", "/bookings/1")),
                new Sent(TOKEN, new PushContent(detailed, "예약 확정", "예약이 확정됐어요.\n재료가 떨어졌어요.", "/bookings/1")));
        assertThat(jdbc.sql("select distinct status from push_delivery").query(String.class).list())
                .containsExactly("SENT");
    }

    @Test
    void 일시_실패면_간격을_두고_다시_보낸다() {
        pushes.answer(TOKEN, PushResult.retry("500"));
        newNotification(guestId, "CUSTOMER", null);
        assertThat(dispatch()).hasSize(1);
        assertThat(dispatchAfter(Duration.ofSeconds(9))).isEmpty();
        assertThat(dispatchAfter(Duration.ofSeconds(1))).hasSize(1);
        assertThat(dispatchAfter(Duration.ofSeconds(29))).isEmpty();
        pushes.succeed(TOKEN);
        assertThat(dispatchAfter(Duration.ofSeconds(1))).hasSize(1);

        assertThat(delivery().status()).isEqualTo("SENT");
        assertThat(delivery().attempts()).isEqualTo(3);
        assertThat(dispatchAfter(Duration.ofMinutes(30))).isEmpty();
    }

    @Test
    void 다섯_번_다시_보내도_실패하면_끝낸다() {
        pushes.answer(TOKEN, PushResult.retry("500"));
        newNotification(guestId, "CUSTOMER", null);
        assertThat(dispatch()).hasSize(1);
        for (Duration interval : List.of(Duration.ofSeconds(10), Duration.ofSeconds(30), Duration.ofMinutes(2),
                Duration.ofMinutes(10), Duration.ofMinutes(30))) {
            assertThat(delivery().status()).isEqualTo("PENDING");
            assertThat(dispatchAfter(interval.minusSeconds(1))).isEmpty();
            assertThat(dispatchAfter(Duration.ofSeconds(1))).hasSize(1);
        }

        assertThat(delivery().status()).isEqualTo("FAILED");
        assertThat(delivery().attempts()).isEqualTo(6);
    }

    @Test
    void 만든_지_1시간이_지난_알림은_보내지_않는다() {
        newNotification(guestId, "CUSTOMER", null);
        time.advance(Duration.ofHours(1).minusSeconds(1));
        long second = newNotification(guestId, "CUSTOMER", null);
        time.advance(Duration.ofSeconds(1));

        assertThat(dispatch()).extracting(sent -> sent.content().notificationId()).containsExactly(second);
        assertThat(jdbc.sql("select status from push_delivery order by notification_id").query(String.class).list())
                .containsExactly("EXPIRED", "SENT");
    }

    @Test
    void 거절되면_다시_보내지_않고_기기는_남긴다() {
        pushes.answer(TOKEN, PushResult.rejected("MessageTooBig"));
        newNotification(guestId, "CUSTOMER", null);
        dispatch();

        assertThat(delivery().status()).isEqualTo("FAILED");
        assertThat(dispatchAfter(Duration.ofMinutes(30))).isEmpty();
        assertThat(count("notification_device")).isEqualTo(1);
    }

    @Test
    void 보내던_중에_꺼지면_2분_뒤_다시_보낸다() {
        newNotification(guestId, "CUSTOMER", null);
        queue.expand();
        PushDelivery left = queue.claim(PushRoute.APP, 100).deliveries().getFirst();

        assertThat(dispatchAfter(Duration.ofMinutes(2).minusSeconds(1))).isEmpty();
        assertThat(dispatchAfter(Duration.ofSeconds(1))).hasSize(1);
        assertThat(delivery().status()).isEqualTo("SENT");
        // 늦게 돌아온 앞의 결과는 버림
        queue.finish(Map.of(left, PushResult.rejected("늦음")));
        assertThat(delivery().status()).isEqualTo("SENT");
    }

    @Test
    void 발송기가_둘이어도_한_번씩만_보낸다() throws Exception {
        expectOk(registerBrowser(web, BROWSER, ENDPOINT));
        for (int i = 0; i < 150; i++) {
            newNotification(guestId, "CUSTOMER", null);
        }
        Callable<Void> all = () -> {
            dispatcher.dispatch(PushRoute.APP);
            dispatcher.dispatch(PushRoute.WEB);
            return null;
        };
        ConcurrentRequests.together(List.of(all, all));
        // 서로 잠근 행을 건너뛴 것까지 마저 보냄
        List<Sent> sent = dispatch();

        assertThat(sent).hasSize(300);
        assertThat(new HashSet<>(sent)).hasSize(300);
        assertThat(jdbc.sql("select count(*) from push_delivery where status = 'SENT'").query(Integer.class).single())
                .isEqualTo(300);
    }

    // 009 quickstart 4장: 많은 회원에게 가는 공지가 예약 알림을 늦추지 않아야 함
    @Test
    void 먼저_쌓인_공지보다_예약_알림을_먼저_보낸다() {
        newNotices(250);
        long expandedLater = newNotification(guestId, "CUSTOMER", null);
        queue.expand();
        assertThat(jdbc.sql("select push_status from notification where id = ?").param(expandedLater)
                .query(String.class).single()).isEqualTo("QUEUED");
        assertThat(queue.claim(PushRoute.APP, 1).deliveries()).singleElement()
                .satisfies(first -> assertThat(first.content().notificationId()).isEqualTo(expandedLater));

        assertThat(dispatch()).hasSize(250);
    }

    @Test
    void 공지의_발송_행을_모두_만들기_전에도_보내기_시작한다() {
        newNotices(101);
        List<Integer> waitingWhenSent = new ArrayList<>();
        pushes.onSend(() -> waitingWhenSent.add(
                jdbc.sql("select count(*) from notification where push_status = 'WAITING'").query(Integer.class)
                        .single()));

        assertThat(dispatch()).hasSize(101);
        assertThat(waitingWhenSent).containsExactly(1, 0);
    }

    private void newNotices(int count) {
        jdbc.sql("""
                insert into notification (member_id, inbox, kind, message, target_path, push_status, created_at)
                select ?, 'CUSTOMER', 'NOTICE', '점검 안내 공지가 올라왔어요.', '/notices/1', 'WAITING', ?
                  from generate_series(1, ?)""")
                .param(guestId).param(Timestamp.from(time.instant())).param(count).update();
    }

    @Test
    void 없어진_기기는_지운다() throws Exception {
        expectOk(registerBrowser(web, BROWSER, ENDPOINT));
        pushes.answer(ENDPOINT, PushResult.gone("410"));
        newNotification(guestId, "CUSTOMER", null);
        dispatch();

        assertThat(jdbc.sql("select address from notification_device").query(String.class).list())
                .containsExactly(TOKEN);
        newNotification(guestId, "CUSTOMER", null);
        assertThat(dispatch()).extracting(Sent::address).containsExactly(TOKEN);
    }

    @Test
    void 접수_15분_뒤에_도착을_확인해_없어진_기기를_지운다() {
        newNotification(guestId, "CUSTOMER", null);
        dispatch();
        String ticket = delivery().ticketId();
        assertThat(ticket).isNotNull();
        time.advance(Duration.ofMinutes(15).minusSeconds(1));
        receipts.run();
        assertThat(pushes.takeAskedTickets()).isEmpty();

        // 아직 결과가 없으면 다음에 다시 물음
        time.advance(Duration.ofSeconds(1));
        receipts.run();
        assertThat(pushes.takeAskedTickets()).containsExactly(ticket);
        assertThat(delivery().status()).isEqualTo("SENT");

        pushes.receipt(ticket, PushResult.gone("DeviceNotRegistered"));
        time.advance(Duration.ofMinutes(15));
        receipts.run();
        assertThat(delivery().status()).isEqualTo("FAILED");
        assertThat(count("notification_device")).isZero();
        pushes.takeAskedTickets();
        time.advance(Duration.ofMinutes(15));
        receipts.run();
        assertThat(pushes.takeAskedTickets()).isEmpty();
    }

    @Test
    void 도착했거나_하루가_지나도_알_수_없으면_더_묻지_않는다() {
        newNotification(guestId, "CUSTOMER", null);
        newNotification(guestId, "CUSTOMER", null);
        dispatch();
        List<String> tickets = jdbc.sql("select ticket_id from push_delivery order by id").query(String.class).list();
        pushes.receipt(tickets.getFirst(), PushResult.sent(null));
        time.advance(Duration.ofMinutes(15));
        receipts.run();
        assertThat(pushes.takeAskedTickets()).containsExactlyInAnyOrderElementsOf(tickets);

        time.advance(DAY);
        receipts.run();
        assertThat(pushes.takeAskedTickets()).containsExactly(tickets.getLast());
        time.advance(DAY);
        receipts.run();
        assertThat(pushes.takeAskedTickets()).isEmpty();
        assertThat(count("notification_device")).isEqualTo(1);
    }

    @Test
    void 발송이_고장_나도_확정과_알림함에는_영향이_없고_로그에_내용이_없다(CapturedOutput output) throws Exception {
        App host = host();
        expectOk(registerBrowser(web, BROWSER, ENDPOINT));
        long program = published(host, singleForm(ConfirmMode.APPROVAL));
        long id = requestedBooking(GUEST, newSchedule(program, DAY), 1);
        pushes.breakDown();
        expectOk(process(host, id, "confirmation"));
        assertThat(dispatch()).hasSize(2);

        assertThat(bookingStatus(id)).isEqualTo("CONFIRMED");
        assertThat(expectOk(again(GUEST).get(NOTIFICATIONS)).at("/items/0/kind").asString())
                .isEqualTo("BOOKING_CONFIRMED");
        assertThat(jdbc.sql("select distinct status from push_delivery").query(String.class).list())
                .containsExactly("PENDING");
        assertThat(output.getAll()).contains("푸시 실패").doesNotContain(TOKEN, ENDPOINT, "예약이 확정됐어요");
    }
}
