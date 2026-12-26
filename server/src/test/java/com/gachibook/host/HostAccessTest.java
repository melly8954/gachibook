package com.gachibook.host;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.HostApiTestBase;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** 호스트 API의 권한 (005 SC-001). API를 더하면 아래 목록에도 더한다 */
class HostAccessTest extends HostApiTestBase {

    private record Api(String method, String path) {
    }

    private static List<Api> adminApis() {
        return List.of(new Api("GET", REVIEWS), new Api("GET", REVIEWS + "/pending-count"),
                new Api("GET", REVIEWS + "/1"), new Api("POST", REVIEWS + "/1/approval"),
                new Api("POST", REVIEWS + "/1/rejection"), new Api("GET", HOSTS), new Api("GET", HOSTS + "/1"),
                new Api("GET", HOSTS + "/1/programs"),
                new Api("POST", HOSTS + "/1/suspension"), new Api("POST", HOSTS + "/1/suspension-release"));
    }

    private static List<Api> hostApis() {
        return List.of(new Api("GET", HOST_ME), new Api("GET", PROFILE), new Api("PUT", PROFILE),
                new Api("PUT", NAME_REQUEST), new Api("GET", RESIGNATION), new Api("POST", RESIGNATION));
    }

    private static List<Api> memberApis() {
        return List.of(new Api("GET", APPLICATION), new Api("POST", APPLICATION));
    }

    @ParameterizedTest
    @MethodSource("adminApis")
    void 관리자_API는_최고_관리자와_운영_담당만_쓴다(Api api) throws Exception {
        App host = approvedHost(EMAIL, "흙과손");
        // 회원의 로그인은 관리자 영역에서 로그인으로 치지 않음
        expectError(call(host, api), 401, "UNAUTHENTICATED");
        expectError(call(new App(), api), 401, "UNAUTHENTICATED");

        Staff content = staff(Role.CONTENT);
        String body = "{\"version\":0,\"reason\":\"사유\"}";
        expectError(api.method().equals("GET") ? content.get(api.path()) : content.post(api.path(), body),
                403, "FORBIDDEN");
        for (Role role : List.of(Role.SUPER_ADMIN, Role.OPERATIONS)) {
            Staff allowed = staff(role);
            assertThat((api.method().equals("GET") ? allowed.get(api.path()) : allowed.post(api.path(), body))
                    .statusCode()).isIn(200, 404, 409);
        }
    }

    @ParameterizedTest
    @MethodSource("hostApis")
    void 호스트_API는_활동_중이거나_정지된_호스트만_쓴다(Api api) throws Exception {
        expectError(call(new App(), api), 401, "UNAUTHENTICATED");
        expectError(call(loggedIn("b@example.com"), api), 403, "FORBIDDEN");

        App host = approvedHost(EMAIL, "흙과손");
        // 권한을 통과했는지만 봄. 처리 결과는 기능마다 따로 확인함
        assertThat(call(host, api).statusCode()).isNotIn(401, 403);
        // 앞의 요청이 그만두기면 되돌림
        setHostStatus(EMAIL, "ACTIVE");
        suspended(EMAIL);
        assertThat(call(host, api).statusCode()).isNotIn(401, 403);
        setHostStatus(EMAIL, "RESIGNED");
        expectError(call(host, api), 403, "FORBIDDEN");
        assertThat(expectOk(host.me()).get("host").asBoolean()).isFalse();
    }

    @Test
    void 정지된_호스트는_자기_상태를_본다() throws Exception {
        App host = approvedHost(EMAIL, "흙과손");
        suspended(EMAIL);

        assertThat(expectOk(host.get(HOST_ME)).get("status").asString()).isEqualTo("SUSPENDED");
        assertThat(expectOk(host.me()).get("host").asBoolean()).isTrue();
    }

    @ParameterizedTest
    @MethodSource("memberApis")
    void 신청_API는_로그인해야_쓴다(Api api) throws Exception {
        expectError(call(new App(), api), 401, "UNAUTHENTICATED");
    }

    @Test
    void 웹의_신청은_CSRF_헤더가_있어야_한다() throws Exception {
        newMember(EMAIL);
        Web web = new Web();
        expectOk(login(web, EMAIL, PASSWORD));

        expectError(apply(web.copy().withoutCsrf(), "흙과손"), 403, "CSRF_INVALID");
        expectCreated(apply(web, "흙과손"));
    }

    private java.net.http.HttpResponse<String> call(Client client, Api api) throws Exception {
        String body = body(businessForm("흙과손"));
        return switch (api.method()) {
            case "GET" -> client.get(api.path());
            case "PUT" -> client.put(api.path(), body);
            default -> client.post(api.path(), body);
        };
    }
}
