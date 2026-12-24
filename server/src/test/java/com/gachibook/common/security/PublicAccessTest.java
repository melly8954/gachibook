package com.gachibook.common.security;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.gachibook.support.ApiTestBase;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.TestPropertySource;

class PublicAccessTest extends ApiTestBase {

    @Test
    void 방문자는_허용_목록에_있는_API만_쓴다() throws Exception {
        expectOk(get("/api/probe/public"));
        expectError(get("/api/probe/me"), 401, "UNAUTHENTICATED");
        expectError(send("POST", "/api/probe/public", request -> request), 401, "UNAUTHENTICATED");
    }

    @Test
    void 만료된_로그인을_들고_와도_공개_API는_열린다() throws Exception {
        expectOk(get("/api/probe/public", cookie(MEMBER, 999)));
    }

    @Test
    void 상태_확인은_상태_값만_준다() throws Exception {
        HttpResponse<String> response = get("/actuator/health");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("{\"status\":\"UP\"}");
    }

    @Test
    void 사진과_명세는_설정이_켜져_있으면_로그인_없이_열린다() throws Exception {
        assertThat(get("/files/probe").statusCode()).isEqualTo(200);
        assertThat(get("/v3/api-docs").statusCode()).isEqualTo(200);
        assertThat(get("/swagger-ui/index.html").statusCode()).isEqualTo(200);
    }

    @Test
    void 접속_주소는_전달_서버가_붙인_값만_믿는다() throws Exception {
        // 앞의 값은 사용자가 꾸며 넣을 수 있고, 마지막 값은 전달 서버가 본 실제 주소다
        var data = expectOk(send("GET", "/api/probe/public",
                request -> request.header("X-Forwarded-For", "198.51.100.1, 203.0.113.9")));

        assertThat(data.asString()).isEqualTo("203.0.113.9");
    }

    @Test
    void 사설망_주소는_전달_서버로_믿지_않는다() throws Exception {
        var data = expectOk(send("GET", "/api/probe/public",
                request -> request.header("X-Forwarded-For", "198.51.100.1, 192.168.0.20")));

        assertThat(data.asString()).isEqualTo("192.168.0.20");
    }

    @Test
    void 호스트_API나_넓은_패턴은_공개로_등록할_수_없다() {
        assertThatIllegalArgumentException().isThrownBy(() -> new PublicApi(HttpMethod.GET, "/api/host/probe"));
        for (String pattern : List.of("/**", "/api/**", "/api/{any}/list", "/api/host", "/api/admin/**")) {
            assertThatIllegalArgumentException().isThrownBy(() -> new PublicApi(HttpMethod.GET, pattern));
        }
        new PublicApi(HttpMethod.GET, "/api/notices/{noticeId}");
        assertThatIllegalArgumentException().isThrownBy(() -> new PublicApi(null, "/api/notices"));
    }

    @Nested
    @TestPropertySource(properties = {
            "springdoc.api-docs.enabled=false",
            "springdoc.swagger-ui.enabled=false",
            "gachibook.storage.serve-local-files=false"
    })
    class 설정을_끄면 {

        @ParameterizedTest
        @ValueSource(strings = {"/v3/api-docs", "/swagger-ui/index.html", "/files/probe"})
        void 막힌다(String path) throws Exception {
            expectError(get(path), 401, "UNAUTHENTICATED");
        }
    }
}
