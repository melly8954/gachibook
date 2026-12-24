package com.gachibook.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.PrincipalType;
import com.gachibook.support.probe.ProbeItemController;
import com.gachibook.support.probe.ProbeItemService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 시험용 API를 실제 HTTP로 부르는 테스트의 기반. /error와 업로드 한도는 실제 Tomcat이 있어야 드러난다
 *
 * <p>명세 내보내기에 시험용 API가 섞이지 않게 IntegrationTestBase와 나눈다.
 */
@Import({TestAuthentication.class, FakeAccountStatusReader.Config.class, ProbeController.class,
        MutableClock.Config.class, ProbeItemController.class, ProbeItemService.class})
public abstract class ApiTestBase extends IntegrationTestBase {

    private static final HttpClient CLIENT = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    @Autowired
    protected FakeAccountStatusReader members;

    @Autowired
    protected FakeAccountStatusReader operators;

    @Autowired
    protected MutableClock clock;

    @AfterEach
    void resetClock() {
        clock.reset();
    }

    @BeforeEach
    void clearAccounts() {
        members.clear();
        operators.clear();
    }

    protected HttpResponse<String> get(String path) throws Exception {
        return send("GET", path, request -> request);
    }

    protected HttpResponse<String> get(String path, UnaryOperator<HttpRequest.Builder> login) throws Exception {
        return send("GET", path, login);
    }

    protected HttpResponse<String> send(String method, String path, UnaryOperator<HttpRequest.Builder> customizer)
            throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, HttpRequest.BodyPublishers.noBody());
        return CLIENT.send(customizer.apply(request).build(), HttpResponse.BodyHandlers.ofString());
    }

    protected HttpResponse<String> sendJson(String method, String path, UnaryOperator<HttpRequest.Builder> login,
            String body) throws Exception {
        return send(method, path, request -> login.apply(request)
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body)));
    }

    /** 사진 올리기처럼 file 칸 하나에 파일을 담아 보낸다. 파일 이름은 늘 a.jpg다 */
    protected HttpResponse<String> sendFile(String path, byte[] file, UnaryOperator<HttpRequest.Builder> login)
            throws Exception {
        return sendFile(path, null, file, login);
    }

    protected HttpResponse<String> sendFile(String path, String purpose, byte[] file,
            UnaryOperator<HttpRequest.Builder> login) throws Exception {
        String purposePart = purpose == null ? ""
                : "--b\r\nContent-Disposition: form-data; name=\"purpose\"\r\n\r\n" + purpose + "\r\n";
        byte[] head = (purposePart + "--b\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] tail = "\r\n--b--\r\n".getBytes(StandardCharsets.UTF_8);
        return send("POST", path, request -> login.apply(request)
                .header("Content-Type", "multipart/form-data; boundary=b")
                .POST(HttpRequest.BodyPublishers.ofByteArrays(List.of(head, file, tail))));
    }

    /** 응답으로 받은 사진 주소를 로그인 없이 연다 */
    protected HttpResponse<byte[]> getFile(String url) throws Exception {
        URI stored = URI.create(url);
        assertThat(stored.isAbsolute()).isTrue();
        // 테스트 서버의 포트는 실행할 때마다 달라 설정한 기준 주소와 다름
        return CLIENT.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + stored.getPath())).build(),
                HttpResponse.BodyHandlers.ofByteArray());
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

    /** 성공 응답의 모양을 확인하고 data를 꺼낸다 */
    protected JsonNode expectOk(HttpResponse<String> response) {
        return expectSuccess(response, 200);
    }

    protected JsonNode expectCreated(HttpResponse<String> response) {
        return expectSuccess(response, 201);
    }

    private JsonNode expectSuccess(HttpResponse<String> response, int status) {
        JsonNode body = wrapped(response, status);
        assertThat(body.get("success").asBoolean()).isTrue();
        assertThat(body.get("error").isNull()).isTrue();
        return body.get("data");
    }

    /** 실패 응답의 모양을 확인하고 error를 꺼낸다 */
    protected JsonNode expectError(HttpResponse<String> response, int status, String code) {
        JsonNode body = wrapped(response, status);
        assertThat(body.get("success").asBoolean()).isFalse();
        assertThat(body.get("data").isNull()).isTrue();
        JsonNode error = body.get("error");
        assertThat(error.propertyNames())
                .containsExactlyInAnyOrder("code", "message", "fieldErrors", "details", "traceId");
        assertThat(error.get("code").asString()).isEqualTo(code);
        assertThat(error.get("traceId").asString()).hasSize(16);
        return error;
    }

    private JsonNode wrapped(HttpResponse<String> response, int status) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/json");
        JsonNode body = json.readTree(response.body());
        assertThat(body.propertyNames()).containsExactlyInAnyOrder("success", "data", "error");
        return body;
    }
}
