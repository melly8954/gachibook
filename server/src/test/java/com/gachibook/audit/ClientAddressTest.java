package com.gachibook.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gachibook.support.OperatorApiTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 기록에 남길 접속 위치 (012 research R7). 테스트는 믿는 주소인 127.0.0.1에서 요청한다 */
class ClientAddressTest extends OperatorApiTestBase {

    private static final String PROBE = "/api/admin/probe/client-address";

    private Browser admin;

    @BeforeEach
    void login() throws Exception {
        admin = superAdmin();
    }

    @Test
    void 전달_헤더가_없으면_연결한_주소다() throws Exception {
        assertThat(address(null)).isIn("127.0.0.1", "0:0:0:0:0:0:0:1");
    }

    @Test
    void 믿는_주소가_넘긴_헤더에서_마지막_주소를_읽는다() throws Exception {
        assertThat(address("203.0.113.7")).isEqualTo("203.0.113.7");
        // 앞의 주소는 사용자가 꾸며 보낼 수 있음
        assertThat(address("198.51.100.1, 203.0.113.7")).isEqualTo("203.0.113.7");
    }

    @Test
    void 요청_밖에서는_예외다() {
        assertThatThrownBy(ClientAddress::current).isInstanceOf(IllegalStateException.class);
    }

    private String address(String forwardedFor) throws Exception {
        String cookie = "gb_operator_access=" + admin.cookie("gb_operator_access");
        return expectOk(get(PROBE, request -> {
            request.header("Cookie", cookie);
            return forwardedFor == null ? request : request.header("X-Forwarded-For", forwardedFor);
        })).asString();
    }
}
