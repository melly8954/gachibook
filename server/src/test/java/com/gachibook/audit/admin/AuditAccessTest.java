package com.gachibook.audit.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.HostApiTestBase;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** 운영 기록은 최고 관리자만 볼 수 있는지 (012 FR-010, SC-002) */
class AuditAccessTest extends HostApiTestBase {

    // 양식을 권한보다 먼저 확인하므로 양식은 맞게 보냄
    private static final String CHECK = "{\"month\":\"2000-01\"}";

    private record Api(String method, String path) {
    }

    private static List<Api> apis() {
        return List.of(new Api("GET", "/api/admin/audit-logs"), new Api("GET", "/api/admin/audit-logs/0/changes"),
                new Api("GET", "/api/admin/audit-logs/filter-options"), new Api("GET", "/api/admin/access-logs"),
                new Api("GET", "/api/admin/purge-logs"),
                new Api("GET", "/api/admin/audit-checks"),
                new Api("POST", "/api/admin/audit-checks"));
    }

    @ParameterizedTest
    @MethodSource("apis")
    void 최고_관리자만_쓴다(Api api) throws Exception {
        expectError(call(new App(), api), 401, "UNAUTHENTICATED");
        // 회원의 로그인은 관리자 영역에서 로그인으로 치지 않음
        expectError(call(approvedHost(EMAIL, "흙과손"), api), 401, "UNAUTHENTICATED");
        for (Role role : List.of(Role.OPERATIONS, Role.CONTENT)) {
            expectError(call(staff(role), api), 403, "FORBIDDEN");
        }

        // 권한을 통과했는지만 봄. 없는 기록은 404이고, 점검할 수 없는 달은 400이다
        assertThat(call(staff(Role.SUPER_ADMIN), api).statusCode())
                .isEqualTo(api.method().equals("POST") ? 400 : api.path().contains("/0/") ? 404 : 200);
    }

    private static HttpResponse<String> call(Client client, Api api) throws Exception {
        return api.method().equals("GET") ? client.get(api.path()) : client.post(api.path(), CHECK);
    }

    private static HttpResponse<String> call(Staff staff, Api api) throws Exception {
        return api.method().equals("GET") ? staff.get(api.path()) : staff.post(api.path(), CHECK);
    }
}
