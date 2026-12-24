package com.gachibook.common.login;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static com.gachibook.common.security.PrincipalType.OPERATOR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.support.OperatorApiTestBase;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

class LoginFailureLimiterTest extends OperatorApiTestBase {

    private static final String EMAIL = "a@gachibook.example";

    @Autowired
    LoginFailureLimiter limiter;

    @Autowired
    TransactionTemplate transaction;

    @Test
    void 다섯_번_틀리면_다음부터_막고_남은_시간을_알려_준다() {
        fail(OPERATOR, 5);

        LoginRejectedException blocked = blocked(OPERATOR);
        assertThat(blocked.code()).isEqualTo(ErrorCode.LOGIN_BLOCKED);
        assertThat(blocked.details()).isEqualTo(new LoginRejectedException.RetryAfter(600));
    }

    @Test
    void 막는_동안의_시도는_시간을_늘리지_않고_십_분_뒤_0부터_센다() {
        fail(OPERATOR, 5);
        time.advance(Duration.ofMinutes(10).minusMillis(500));
        assertThat(blocked(OPERATOR).details()).isEqualTo(new LoginRejectedException.RetryAfter(1));

        time.advance(Duration.ofMillis(500));
        fail(OPERATOR, 4);
        assertThat(blocked(OPERATOR)).isNull();
        fail(OPERATOR, 1);
        assertThat(blocked(OPERATOR)).isNotNull();
    }

    @Test
    void 스물네_시간_동안_실패가_없으면_0부터_센다() {
        fail(OPERATOR, 4);
        time.advance(Duration.ofHours(24));
        fail(OPERATOR, 4);

        assertThat(blocked(OPERATOR)).isNull();
    }

    @Test
    void 성공하면_0부터_센다() {
        fail(OPERATOR, 4);
        transaction.executeWithoutResult(tx -> limiter.clear(OPERATOR, EMAIL));
        fail(OPERATOR, 4);

        assertThat(blocked(OPERATOR)).isNull();
    }

    @Test
    void 회원과_운영자는_따로_센다() {
        fail(OPERATOR, 5);

        assertThat(blocked(MEMBER)).isNull();
    }

    @Test
    void 동시에_여러_번_보내도_다섯_번만_확인한다() throws Exception {
        AtomicInteger checked = new AtomicInteger();
        Callable<Void> attempt = () -> {
            try {
                transaction.executeWithoutResult(tx -> {
                    limiter.begin(OPERATOR, EMAIL);
                    checked.incrementAndGet();
                    limiter.recordFailure(OPERATOR, EMAIL);
                });
            } catch (LoginRejectedException e) {
                // 막힌 시도
            }
            return null;
        };
        try (var threads = Executors.newFixedThreadPool(20)) {
            List<Callable<Void>> attempts = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                attempts.add(attempt);
            }
            for (Future<Void> result : threads.invokeAll(attempts)) {
                result.get();
            }
        }

        assertThat(checked).hasValue(5);
    }

    @Test
    void 오래된_기록만_지우고_다른_요청이_쓰는_행은_건너뛴다() {
        fail(OPERATOR, 1);
        fail(MEMBER, 1);
        time.advance(Duration.ofHours(24));
        transaction.executeWithoutResult(tx -> {
            jdbc.sql("select 1 from login_failure where principal_type = 'MEMBER' for update").query().singleValue();
            limiter.deleteOld();
        });

        assertThat(jdbc.sql("select principal_type from login_failure").query(String.class).list())
                .containsExactly("MEMBER");
    }

    private void fail(PrincipalType type, int times) {
        for (int i = 0; i < times; i++) {
            transaction.executeWithoutResult(tx -> {
                limiter.begin(type, EMAIL);
                limiter.recordFailure(type, EMAIL);
            });
        }
    }

    private LoginRejectedException blocked(PrincipalType type) {
        return catchThrowableOfType(LoginRejectedException.class,
                () -> transaction.executeWithoutResult(tx -> limiter.begin(type, EMAIL)));
    }
}
