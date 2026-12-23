package com.gachibook.common.response;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.support.IntegrationTestBase;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 오류 응답의 모양과 상태 코드 확인. /error와 업로드 한도는 실제 Tomcat이 있어야 드러나 HTTP로 부른다 */
@ExtendWith(OutputCaptureExtension.class)
@Import(ApiErrorResponseTest.Config.class)
class ApiErrorResponseTest extends IntegrationTestBase {

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    @Test
    void 성공은_data에_담고_일시는_KST로_준다() throws Exception {
        JsonNode body = expect(send("GET", "/api/probe/time", null, null), 200, null);

        assertThat(body.get("success").asBoolean()).isTrue();
        assertThat(body.at("/data/at").asString()).isEqualTo("2026-12-20T14:00:00+09:00");
        assertThat(body.get("error").isNull()).isTrue();
    }

    @Test
    void 내용_없는_성공은_200과_null이다() throws Exception {
        JsonNode body = expect(send("DELETE", "/api/probe", null, null), 200, null);

        assertThat(body.get("data").isNull()).isTrue();
    }

    @Test
    void 관리_목록은_공통_목록_모양이다() throws Exception {
        JsonNode data = expect(send("GET", "/api/probe/list?page=2&size=10&sort=createdAt,desc", null, null), 200, null)
                .get("data");

        assertThat(data.propertyNames()).containsExactlyInAnyOrder("items", "page", "size", "totalElements", "totalPages");
        assertThat(data.get("page").asInt()).isEqualTo(2);
        assertThat(data.get("totalPages").asInt()).isEqualTo(2);
    }

    @Test
    void 목록_요청_값이_틀리면_칸별_오류를_준다() throws Exception {
        JsonNode error = expect(send("GET", "/api/probe/list?size=15", null, null), 400, "VALIDATION_FAILED").get("error");
        assertThat(error.at("/fieldErrors/0/field").asString()).isEqualTo("size");

        expect(send("GET", "/api/probe/list?size=abc", null, null), 400, "BAD_REQUEST");
    }

    @Test
    void 입력_검사_실패는_경로와_함께_주고_입력한_값은_싣지_않는다() throws Exception {
        HttpResponse<String> response = send("POST", "/api/probe", "application/json",
                "{\"secret\":\"입력한값\",\"rows\":[{\"title\":\"\"}]}");
        JsonNode error = expect(response, 400, "VALIDATION_FAILED").get("error");

        assertThat(error.at("/fieldErrors/0/field").asString()).isEqualTo("rows[0].title");
        assertThat(response.body()).doesNotContain("입력한값");
    }

    @Test
    void Spring이_내는_4xx는_원래_상태를_지킨다() throws Exception {
        expect(send("PUT", "/api/probe", "application/json", "{}"), 405, "METHOD_NOT_ALLOWED");
        expect(send("POST", "/api/probe", "text/plain", "a"), 415, "UNSUPPORTED_MEDIA_TYPE");
        expect(send("POST", "/api/probe", "application/json", "{"), 400, "BAD_REQUEST");
        expect(send("GET", "/api/probe/time?at=x", null, null), 400, "BAD_REQUEST");
        expect(send("GET", "/api/none", null, null), 404, "NOT_FOUND");
        expect(send("GET", "/api/probe/status", null, null), 422, "BAD_REQUEST");
        expect(send("POST", "/api/probe/upload", "multipart/form-data", "a"), 400, "BAD_REQUEST");
    }

    @Test
    void 업무_예외는_코드와_details를_준다() throws Exception {
        JsonNode error = expect(send("GET", "/api/probe/processed", null, null), 409, "ALREADY_PROCESSED").get("error");

        assertThat(error.at("/details/currentStatus").asString()).isEqualTo("APPROVED");
        assertThat(error.get("fieldErrors").isNull()).isTrue();
    }

    @Test
    void 처리하지_못한_예외는_500이고_로그에서_같은_번호로_찾는다(CapturedOutput output) throws Exception {
        for (String path : List.of("/api/probe/boom", "/api/probe/filter-boom")) {
            HttpResponse<String> response = send("GET", path, null, null);
            String traceId = expect(response, 500, "TEMPORARY_ERROR").at("/error/traceId").asString();

            assertThat(traceId).hasSize(16);
            assertThat(output.getOut()).contains("[" + traceId + "]");
            assertThat(response.body()).doesNotContain("내부 사정");
        }
    }

    @Test
    void 큰_사진은_컨트롤러와_필터_어디서_걸려도_413이다() throws Exception {
        int overFile = 10 * 1024 * 1024 + 1;
        expect(upload("/api/probe/upload", overFile), 413, "IMAGE_TOO_LARGE");
        expect(upload("/api/probe/upload", 40 * 1024 * 1024), 413, "IMAGE_TOO_LARGE");
        expect(upload("/api/probe/upload?parts-in-filter", overFile), 413, "IMAGE_TOO_LARGE");
        expect(upload("/api/probe/upload", 10 * 1024 * 1024), 200, null);
    }

    @Test
    void 오류_없이_연_error_경로는_404다() throws Exception {
        expect(send("GET", "/error", null, null), 404, "NOT_FOUND");
    }

    private JsonNode expect(HttpResponse<String> response, int status, String code) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/json");
        JsonNode body = json.readTree(response.body());
        assertThat(body.propertyNames()).containsExactlyInAnyOrder("success", "data", "error");
        assertThat(body.get("success").asBoolean()).isEqualTo(code == null);
        if (code != null) {
            assertThat(body.at("/error/code").asString()).isEqualTo(code);
            assertThat(body.get("data").isNull()).isTrue();
            assertThat(body.get("error").propertyNames())
                    .containsExactlyInAnyOrder("code", "message", "fieldErrors", "details", "traceId");
        }
        return body;
    }

    private HttpResponse<String> send(String method, String path, String contentType, String body) throws Exception {
        return sendBytes(method, path, contentType, body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> upload(String path, int size) throws Exception {
        byte[] head = ("--b\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] tail = "\r\n--b--\r\n".getBytes(StandardCharsets.UTF_8);
        byte[] body = new byte[head.length + size + tail.length];
        System.arraycopy(head, 0, body, 0, head.length);
        System.arraycopy(tail, 0, body, head.length + size, tail.length);
        return sendBytes("POST", path, "multipart/form-data; boundary=b", body);
    }

    private HttpResponse<String> sendBytes(String method, String path, String contentType, byte[] body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, HttpRequest.BodyPublishers.ofByteArray(body));
        if (contentType != null) {
            request.header("Content-Type", contentType);
        }
        try (HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    @TestConfiguration
    @Import(Probe.class)
    static class Config {

        // 이 테스트는 응답 모양만 본다. 권한 규칙은 단위 A의 테스트가 확인한다
        @Bean
        SecurityFilterChain openForProbe(HttpSecurity http) {
            return http.csrf(AbstractHttpConfigurer::disable)
                    .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                    .build();
        }

        @Bean
        OncePerRequestFilter probeFilter() {
            return new OncePerRequestFilter() {
                @Override
                protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                        FilterChain chain) throws ServletException, IOException {
                    if (request.getRequestURI().endsWith("/filter-boom")) {
                        throw new IllegalStateException("내부 사정");
                    }
                    if ("parts-in-filter".equals(request.getQueryString())) {
                        request.getParts();
                    }
                    chain.doFilter(request, response);
                }
            };
        }
    }

    record Row(@NotBlank String title) {
    }

    record Form(String secret, @Valid List<Row> rows) {
    }

    record Time(Instant at) {
    }

    @RestController
    @RequestMapping("/api/probe")
    static class Probe {

        @GetMapping("/time")
        ApiResult<Time> time(@RequestParam(required = false) Long at) {
            return ApiResult.ok(new Time(Instant.parse("2026-12-20T05:00:00Z")));
        }

        @DeleteMapping
        ApiResult<Void> delete() {
            return ApiResult.ok();
        }

        @GetMapping("/list")
        ApiResult<PageResponse<String>> list(PageQuery query) {
            var pageable = query.toPageable(Set.of("createdAt"), Sort.by("createdAt"));
            return ApiResult.ok(PageResponse.from(new PageImpl<>(List.of("a"), pageable, 11)));
        }

        @PostMapping
        ApiResult<Void> create(@Valid @RequestBody Form form) {
            return ApiResult.ok();
        }

        @PostMapping("/upload")
        ApiResult<Long> upload(@RequestParam MultipartFile file) {
            return ApiResult.ok(file.getSize());
        }

        @GetMapping("/status")
        ApiResult<Void> status() {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT);
        }

        @GetMapping("/processed")
        ApiResult<Void> processed() {
            throw new BusinessException(ErrorCode.ALREADY_PROCESSED, ErrorCode.ALREADY_PROCESSED.defaultMessage(),
                    Map.of("currentStatus", "APPROVED"));
        }

        @GetMapping("/boom")
        ApiResult<Void> boom() {
            throw new IllegalStateException("내부 사정");
        }
    }
}
