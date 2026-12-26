package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.ProgramApiTestBase;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** 프로그램 API의 권한과 소유 (006 시나리오 5, 001 FR-016). API를 더하면 아래 목록에도 더한다 */
class ProgramAccessTest extends ProgramApiTestBase {

    private record Api(String method, String path, String body) {
    }

    private static final String TITLE = "{\"title\":\"물레 체험\",\"version\":0}";

    private static final String SCHEDULES = PROGRAMS + "/{id}/schedules";
    private static final String SCHEDULE = """
            {"sessions":[{"startAt":"2027-01-13T19:00:00+09:00"}],"capacity":10,"version":0}""";

    private long scheduleId;

    private static List<Api> collectionApis() {
        return List.of(new Api("GET", PROGRAMS, null), new Api("POST", PROGRAMS, TITLE),
                new Api("GET", "/api/host/addresses?query=test", null));
    }

    private static List<Api> itemApis() {
        return List.of(new Api("GET", PROGRAMS + "/{id}", null), new Api("PUT", PROGRAMS + "/{id}", TITLE),
                new Api("POST", PROGRAMS + "/{id}/publication", "{\"version\":0}"),
                new Api("POST", PROGRAMS + "/{id}/unpublication", null),
                new Api("POST", PROGRAMS + "/{id}/copy", null),
                new Api("DELETE", PROGRAMS + "/{id}?version=0", null),
                new Api("GET", SCHEDULES, null), new Api("POST", SCHEDULES, SCHEDULE),
                new Api("GET", SCHEDULES + "/{scheduleId}", null), new Api("PUT", SCHEDULES + "/{scheduleId}", SCHEDULE),
                new Api("PUT", SCHEDULES + "/{scheduleId}/capacity", SCHEDULE),
                new Api("POST", SCHEDULES + "/{scheduleId}/cancellation", "{\"reason\":\"사정\",\"version\":0}"),
                new Api("DELETE", SCHEDULES + "/{scheduleId}?version=0", null));
    }

    private static List<Api> allApis() {
        return java.util.stream.Stream.concat(collectionApis().stream(), itemApis().stream()).toList();
    }

    @ParameterizedTest
    @MethodSource("allApis")
    void 호스트만_쓸_수_있다(Api api) throws Exception {
        App host = host();
        long id = created(host, titleOnly());
        scheduleId = newSchedule(id, Duration.ofDays(1)).getId();

        expectError(call(api, id, request -> request), 401, "UNAUTHENTICATED");
        expectError(call(api, id, operatorCookie()), 401, "UNAUTHENTICATED");
        expectError(call(api, id, bearer(loggedIn("c@example.com").accessToken())), 403, "FORBIDDEN");
        setHostStatus(EMAIL, "RESIGNED");
        expectError(call(api, id, bearer(host.accessToken())), 403, "FORBIDDEN");
        assertThat(count("program")).isEqualTo(1);
    }

    @ParameterizedTest
    @MethodSource("itemApis")
    void 남의_프로그램과_없는_프로그램은_404다(Api api) throws Exception {
        long id = created(host(), titleOnly());
        scheduleId = newSchedule(id, Duration.ofDays(1)).getId();
        App other = approvedHost("b@example.com", "나무와손");

        expectError(call(api, id, bearer(other.accessToken())), 404, "NOT_FOUND");
        expectError(call(api, 0, bearer(other.accessToken())), 404, "NOT_FOUND");
        assertThat(count("program")).isEqualTo(1);
        assertThat(programVersion(id)).isZero();
        assertThat(count("program_schedule")).isEqualTo(1);
    }

    @Test
    void 목록에는_자기_것만_있다() throws Exception {
        App host = host();
        long id = created(host, titleOnly());
        App other = approvedHost("b@example.com", "나무와손");
        created(other, titleOnly());

        var items = expectOk(host.get(PROGRAMS)).get("items");
        assertThat(items).hasSize(1);
        assertThat(items.get(0).get("id").asLong()).isEqualTo(id);
    }

    @Test
    void 웹의_변경은_CSRF_헤더가_있어야_한다() throws Exception {
        host();
        Web web = new Web();
        expectOk(login(web, EMAIL, PASSWORD));

        expectError(create(web.copy().withoutCsrf(), titleOnly()), 403, "CSRF_INVALID");
        expectCreated(create(web, titleOnly()));
    }

    private UnaryOperator<HttpRequest.Builder> operatorCookie() {
        String token = staff(Role.SUPER_ADMIN).cookie("gb_operator_access");
        return request -> request.header("Cookie", "gb_operator_access=" + token);
    }

    private static UnaryOperator<HttpRequest.Builder> bearer(String token) {
        return request -> request.header("Authorization", "Bearer " + token);
    }

    private HttpResponse<String> call(Api api, long id, UnaryOperator<HttpRequest.Builder> login) throws Exception {
        String path = api.path().replace("{id}", Long.toString(id)).replace("{scheduleId}", Long.toString(scheduleId));
        return api.body() == null ? send(api.method(), path, login) : sendJson(api.method(), path, login, api.body());
    }
}
