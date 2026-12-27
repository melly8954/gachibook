package com.gachibook.notification.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.ConfirmMode;
import com.gachibook.support.NotificationApiTestBase;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

/** 다른 테스트에서 끄는 발송 스레드를 켜고, 커밋한 직후 스스로 보내는지 확인 (009 SC-001) */
@TestPropertySource(properties = "gachibook.scheduling.enabled=true")
// 켜진 스레드가 남아 다른 테스트의 알림을 보내지 않게 함
@DirtiesContext
class PushThreadTest extends NotificationApiTestBase {

    @Test
    void 확정하면_부르지_않아도_앱과_브라우저에_보낸다() throws Exception {
        App host = host();
        App guest = loggedIn(GUEST);
        expectOk(registerApp(guest, token("one")));
        expectOk(registerBrowser(browser(GUEST, true), BROWSER, endpoint("one")));
        long program = published(host, singleForm(ConfirmMode.APPROVAL));
        long id = requestedBooking(GUEST, newSchedule(program, DAY), 1);
        long started = System.nanoTime();
        expectOk(process(host, id, "confirmation"));

        assertThat(Set.of(pushes.take().address(), pushes.take().address()))
                .containsExactlyInAnyOrder(token("one"), endpoint("one"));
        // 놓친 것을 집는 20초를 기다리지 않고 깨어나야 함
        assertThat((System.nanoTime() - started) / 1_000_000_000).isLessThan(10);
    }
}
