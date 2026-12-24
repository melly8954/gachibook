package com.gachibook.common.response;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;

@ExtendWith(OutputCaptureExtension.class)
class ErrorResponseTest extends ApiTestBase {

    @BeforeEach
    void accounts() {
        members.putMember(5, HostStatus.NONE);
    }

    @Test
    void 성공은_data에_담고_일시는_KST로_준다() throws Exception {
        assertThat(expectOk(call("GET", "/api/probe/time")).get("at").asString())
                .isEqualTo("2026-12-20T14:00:00+09:00");
    }

    @Test
    void 내용_없는_성공은_200과_null이다() throws Exception {
        assertThat(expectOk(call("DELETE", "/api/probe")).isNull()).isTrue();
    }

    @Test
    void 관리_목록은_공통_목록_모양이다() throws Exception {
        JsonNode data = expectOk(call("GET", "/api/probe/list?page=2&size=10&sort=createdAt,desc"));

        assertThat(data.propertyNames()).containsExactlyInAnyOrder("items", "page", "size", "totalElements", "totalPages");
        assertThat(data.get("page").asInt()).isEqualTo(2);
        assertThat(data.get("totalPages").asInt()).isEqualTo(2);
    }

    @Test
    void 목록_요청_값이_틀리면_칸별_오류를_준다() throws Exception {
        JsonNode error = expectError(call("GET", "/api/probe/list?size=15"), 400, "VALIDATION_FAILED");
        assertThat(error.at("/fieldErrors/0/field").asString()).isEqualTo("size");

        expectError(call("GET", "/api/probe/list?size=abc"), 400, "BAD_REQUEST");
    }

    @Test
    void 입력_검사_실패는_경로와_함께_주고_입력한_값은_싣지_않는다() throws Exception {
        HttpResponse<String> response = call("POST", "/api/probe", "application/json",
                "{\"secret\":\"입력한값\",\"rows\":[{\"title\":\"\"}]}");
        JsonNode error = expectError(response, 400, "VALIDATION_FAILED");

        assertThat(error.at("/fieldErrors/0/field").asString()).isEqualTo("rows[0].title");
        assertThat(response.body()).doesNotContain("입력한값");
    }

    @Test
    void Spring이_내는_4xx는_원래_상태를_지킨다() throws Exception {
        expectError(call("PUT", "/api/probe", "application/json", "{}"), 405, "METHOD_NOT_ALLOWED");
        expectError(call("POST", "/api/probe", "text/plain", "a"), 415, "UNSUPPORTED_MEDIA_TYPE");
        expectError(call("POST", "/api/probe", "application/json", "{"), 400, "BAD_REQUEST");
        expectError(call("GET", "/api/probe/time?at=x"), 400, "BAD_REQUEST");
        expectError(call("GET", "/api/none"), 404, "NOT_FOUND");
        expectError(call("GET", "/api/probe/status"), 422, "BAD_REQUEST");
        expectError(call("POST", "/api/probe/upload", "multipart/form-data", "a"), 400, "BAD_REQUEST");
    }

    @Test
    void 업무_예외는_코드와_details를_준다() throws Exception {
        JsonNode error = expectError(call("GET", "/api/probe/processed"), 409, "ALREADY_PROCESSED");

        assertThat(error.at("/details/currentStatus").asString()).isEqualTo("APPROVED");
        assertThat(error.get("fieldErrors").isNull()).isTrue();
    }

    @Test
    void 처리하지_못한_예외는_500이고_로그에서_같은_번호로_찾는다(CapturedOutput output) throws Exception {
        for (String path : List.of("/api/probe/boom", "/api/probe/filter-boom")) {
            HttpResponse<String> response = call("GET", path);
            String traceId = expectError(response, 500, "TEMPORARY_ERROR").get("traceId").asString();

            assertThat(output.getOut()).contains("[" + traceId + "]");
            assertThat(response.body()).doesNotContain("내부 사정");
        }
    }

    @Test
    void 큰_사진은_컨트롤러와_필터_어디서_걸려도_413이다() throws Exception {
        int overFile = 10 * 1024 * 1024 + 1;
        expectError(upload("/api/probe/upload", overFile), 413, "IMAGE_TOO_LARGE");
        expectError(upload("/api/probe/upload", 40 * 1024 * 1024), 413, "IMAGE_TOO_LARGE");
        expectError(upload("/api/probe/upload?parts-in-filter", overFile), 413, "IMAGE_TOO_LARGE");
        expectOk(upload("/api/probe/upload", 10 * 1024 * 1024));
    }

    @Test
    void 쿠키_로그인으로_올린_큰_사진도_500이_아니다() throws Exception {
        int overFile = 10 * 1024 * 1024 + 1;
        // CSRF 토큰이 없으면 필터 순서에 따라 403이나 413 (001 quickstart 4장)
        HttpResponse<String> withoutCsrf = upload("/api/probe/upload", overFile, cookie(MEMBER, 5));
        if (withoutCsrf.statusCode() == 403) {
            expectError(withoutCsrf, 403, "CSRF_INVALID");
        } else {
            expectError(withoutCsrf, 413, "IMAGE_TOO_LARGE");
        }
        expectError(upload("/api/probe/upload", overFile, request -> cookie(MEMBER, "MEMBER-5; XSRF-TOKEN=t")
                .apply(request).header("X-XSRF-TOKEN", "t")), 413, "IMAGE_TOO_LARGE");
    }

    @Test
    void 오류_없이_연_error_경로는_404다() throws Exception {
        expectError(get("/error"), 404, "NOT_FOUND");
    }

    private HttpResponse<String> call(String method, String path) throws Exception {
        return send(method, path, bearer(MEMBER, 5));
    }

    private HttpResponse<String> call(String method, String path, String contentType, String body) throws Exception {
        return call(method, path, contentType, body.getBytes(StandardCharsets.UTF_8), bearer(MEMBER, 5));
    }

    private HttpResponse<String> call(String method, String path, String contentType, byte[] body,
            UnaryOperator<HttpRequest.Builder> login) throws Exception {
        return send(method, path, request -> login.apply(request)
                .header("Content-Type", contentType)
                .method(method, HttpRequest.BodyPublishers.ofByteArray(body)));
    }

    private HttpResponse<String> upload(String path, int size) throws Exception {
        return upload(path, size, bearer(MEMBER, 5));
    }

    private HttpResponse<String> upload(String path, int size, UnaryOperator<HttpRequest.Builder> login)
            throws Exception {
        byte[] head = ("--b\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] tail = "\r\n--b--\r\n".getBytes(StandardCharsets.UTF_8);
        byte[] body = new byte[head.length + size + tail.length];
        System.arraycopy(head, 0, body, 0, head.length);
        System.arraycopy(tail, 0, body, head.length + size, tail.length);
        return call("POST", path, "multipart/form-data; boundary=b", body, login);
    }
}
