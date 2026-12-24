package com.gachibook.support;

import com.gachibook.common.security.AccountStatusReader;
import com.gachibook.common.security.PrincipalResolver;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.support.probe.ProbeItemController;
import com.gachibook.support.probe.ProbeItemService;
import java.net.http.HttpRequest;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.convention.TestBean;

/**
 * 시험용 API를 실제 HTTP로 부르는 테스트의 기반. /error와 업로드 한도는 실제 Tomcat이 있어야 드러난다
 *
 * <p>명세 내보내기에 시험용 API가 섞이지 않게 HttpTestBase와 나눈다.
 */
@Import({TestAuthentication.class, FakeAccountStatusReader.Config.class, ProbeController.class,
        MutableClock.Config.class, ProbeItemController.class, ProbeItemService.class})
public abstract class ApiTestBase extends HttpTestBase {

    @Autowired
    protected FakeAccountStatusReader members;

    protected FakeAccountStatusReader operators;

    @Autowired
    protected MutableClock clock;

    // 이름을 적지 않으면 종류가 같은 회원용 가짜가 바뀔 수 있음
    @TestBean(name = "operatorPrincipalResolver")
    PrincipalResolver operatorResolver;

    @TestBean(name = "operatorAccountStatusReader")
    AccountStatusReader operatorReader;

    static PrincipalResolver operatorResolver() {
        return TestAuthentication.operatorResolver();
    }

    static AccountStatusReader operatorReader() {
        return FakeAccountStatusReader.forOperators();
    }

    @AfterEach
    void resetClock() {
        clock.reset();
    }

    @BeforeEach
    void clearAccounts() {
        operators = (FakeAccountStatusReader) operatorReader;
        members.clear();
        operators.clear();
    }

    /** 웹처럼 쿠키로 로그인 */
    protected static UnaryOperator<HttpRequest.Builder> cookie(PrincipalType type, long id) {
        return cookie(type, TestAuthentication.token(type, id));
    }

    protected static UnaryOperator<HttpRequest.Builder> cookie(PrincipalType cookieOf, String token) {
        return request -> request.header("Cookie", TestAuthentication.cookieName(cookieOf) + "=" + token);
    }

    /** 앱처럼 Authorization 헤더로 로그인 */
    protected static UnaryOperator<HttpRequest.Builder> bearer(PrincipalType type, long id) {
        return request -> request.header("Authorization", "Bearer " + TestAuthentication.token(type, id));
    }
}
