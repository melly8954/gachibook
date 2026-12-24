package com.gachibook.operator.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.OperatorApiTestBase;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SessionLifetimeTest extends OperatorApiTestBase {

    private static final String EMAIL = "a@gachibook.example";
    private Operator operator;
    private Browser browser;

    @BeforeEach
    void login() throws Exception {
        operator = enrolled(EMAIL, Role.OPERATIONS);
        browser = operator.browser();
    }

    @Test
    void 쓰는_동안은_유지되고_30분_쓰지_않으면_끝난다() throws Exception {
        expectOk(browser.me());
        for (int i = 0; i < 2; i++) {
            time.advance(Duration.ofMinutes(28));
            expectError(browser.me(), 401, "UNAUTHENTICATED");
            browser.expectStage(browser.refresh(), "ACTIVE");
            expectOk(browser.me());
        }
        time.advance(Duration.ofMinutes(31));
        browser.expectLoggedOut();
    }

    @Test
    void 갱신과_단계_조회는_사용으로_치지_않는다() throws Exception {
        expectOk(browser.me());
        for (int i = 0; i < 3; i++) {
            time.advance(Duration.ofMinutes(9));
            browser.expectStage(browser.refresh(), "ACTIVE");
            browser.expectStage(browser.session(), "ACTIVE");
        }
        time.advance(Duration.ofMinutes(4));
        // 접근 토큰은 아직 유효하지만 로그인이 끝남
        browser.expectLoggedOut();
    }

    @Test
    void 사용_시각은_1분이_지났을_때만_새로_적는다() throws Exception {
        expectOk(browser.me());
        String first = lastUsed();
        time.advance(Duration.ofSeconds(59));
        expectOk(browser.me());
        assertThat(lastUsed()).isEqualTo(first);
        time.advance(Duration.ofSeconds(1));
        expectOk(browser.me());
        assertThat(lastUsed()).isNotEqualTo(first);
    }

    @Test
    void 계속_써도_12시간_뒤에는_끝난다() throws Exception {
        for (int i = 0; i < 35; i++) {
            time.advance(Duration.ofMinutes(20));
            browser.expectStage(browser.refresh(), "ACTIVE");
            expectOk(browser.me());
        }
        time.advance(Duration.ofMinutes(20));
        browser.expectLoggedOut();
    }

    @Test
    void 로그아웃하면_남은_토큰도_막히고_쿠키가_지워진다() throws Exception {
        Browser copied = browser.copy();
        expectOk(browser.logout());
        assertThat(browser.cookieNames()).containsExactly("XSRF-TOKEN");
        copied.expectLoggedOut();
        // 로그인하지 않았어도 성공
        expectOk(browser.logout());
        expectOk(new Browser().logout());
    }

    @Test
    void 로그인할_때_끝난_기록을_지운다() throws Exception {
        time.advance(Duration.ofHours(12));
        loginAgain(operator);
        assertThat(jdbc.sql("select count(*) from operator_session").query(Integer.class).single()).isEqualTo(1);
    }

    private String lastUsed() {
        return jdbc.sql("select last_used_at::text from operator_session").query(String.class).single();
    }
}
