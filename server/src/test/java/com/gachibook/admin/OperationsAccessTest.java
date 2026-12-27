package com.gachibook.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.program.ConfirmMode;
import com.gachibook.support.BookingApiTestBase;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 운영 관리 API의 권한 (002 FR-001, 011 시나리오 7). API를 더하면 아래 목록에도 더한다 */
class OperationsAccessTest extends BookingApiTestBase {

    private record Api(String method, String path, String body) {
    }

    private App host;
    private long program;
    private List<Api> apis;
    private List<Api> originals;

    @BeforeEach
    void data() throws Exception {
        host = host();
        newMember(GUEST);
        program = published(host, singleForm(ConfirmMode.AUTO));
        long booking = confirmedBooking(GUEST, newSchedule(program, DAY), 1);
        String member = "/api/admin/members/" + memberId(GUEST);
        String one = ADMIN_PROGRAMS + "/" + program;
        // 차례대로 부르면 모두 성공하는 순서
        apis = List.of(new Api("GET", "/api/admin/members", null), new Api("GET", member, null),
                new Api("GET", member + "/bookings", null), new Api("GET", ADMIN_PROGRAMS, null),
                new Api("GET", ADMIN_PROGRAMS + "/filter-options", null), new Api("GET", one, null),
                new Api("GET", one + "/schedules", null), new Api("GET", "/api/admin/bookings", null),
                new Api("GET", "/api/admin/bookings/" + booking, null),
                new Api("POST", one + "/hiding", "{\"reason\":\"사유\"}"),
                new Api("POST", one + "/hiding-release", "{}"),
                new Api("POST", "/api/admin/members/exports", "{}"),
                new Api("POST", "/api/admin/bookings/exports", "{}"));
        originals = List.of(new Api("POST", "/api/admin/members/original-exports", "{\"reason\":\"사유\"}"),
                new Api("POST", "/api/admin/bookings/original-exports", "{\"reason\":\"사유\"}"));
    }

    @Test
    void 콘텐츠_담당은_403이고_회원과_로그인하지_않은_사람은_401이다() throws Exception {
        Staff content = staff(Role.CONTENT);
        for (Api api : Stream.concat(apis.stream(), originals.stream()).toList()) {
            expectError(call(api, content), 403, "FORBIDDEN");
            expectError(call(api, request -> request), 401, "UNAUTHENTICATED");
            expectError(call(api, request -> request.header("Authorization", "Bearer " + host.accessToken())),
                    401, "UNAUTHENTICATED");
        }
        assertThat(programValue(program, "status", String.class)).isEqualTo("PUBLIC");
    }

    @Test
    void 운영_담당과_최고_관리자는_모두_쓸_수_있다() throws Exception {
        for (Role role : List.of(Role.OPERATIONS, Role.SUPER_ADMIN)) {
            Staff staff = staff(role);
            for (Api api : apis) {
                assertThat(call(api, staff).statusCode()).as(role + " " + api).isEqualTo(200);
            }
        }
    }

    @Test
    void 원본은_최고_관리자만_내려받는다() throws Exception {
        for (Api api : originals) {
            expectError(call(api, staff(Role.OPERATIONS)), 403, "FORBIDDEN");
            assertThat(call(api, staff(Role.SUPER_ADMIN)).statusCode()).as(api.toString()).isEqualTo(200);
        }
    }

    private static HttpResponse<String> call(Api api, Staff staff) throws Exception {
        return api.body() == null ? staff.get(api.path()) : staff.post(api.path(), api.body());
    }

    private HttpResponse<String> call(Api api, UnaryOperator<HttpRequest.Builder> login) throws Exception {
        return api.body() == null ? send(api.method(), api.path(), login)
                : sendJson(api.method(), api.path(), login, api.body());
    }
}
