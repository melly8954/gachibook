package com.gachibook.member.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.MemberApiTestBase;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 실시간 연결이 부르는 갱신은 로그인을 연장하지 않음 (009 FR-006, research R9) */
class BackgroundRefreshTest extends MemberApiTestBase {

    private static final String REFRESH = AUTH + "refresh";

    @BeforeEach
    void member() {
        newMember(EMAIL);
    }

    private Instant lastUsedAt() {
        return jdbc.sql("select last_used_at from member_session").query(Timestamp.class).single().toInstant();
    }

    private static HttpResponse<String> refreshInBackground(Web web) throws Exception {
        return web.post(REFRESH, "{\"background\":true}");
    }

    @Test
    void 새_토큰을_주되_사용_시각은_그대로다() throws Exception {
        Web web = new Web();
        expectOk(login(web, EMAIL, PASSWORD));
        Instant used = lastUsedAt();
        String before = web.cookie(LoginResponses.ACCESS);
        time.advance(Duration.ofHours(2));

        expectOk(refreshInBackground(web));
        assertThat(web.cookie(LoginResponses.ACCESS)).isNotEqualTo(before);
        assertThat(lastUsedAt()).isEqualTo(used);
    }

    @Test
    void 되풀이해도_24시간_뒤에는_끝난다() throws Exception {
        Web web = new Web();
        expectOk(login(web, EMAIL, PASSWORD));
        for (int hour = 1; hour < 24; hour++) {
            time.advance(Duration.ofHours(1));
            expectOk(refreshInBackground(web));
        }
        time.advance(Duration.ofHours(1));

        expectError(refreshInBackground(web), 401, "UNAUTHENTICATED");
    }

    @Test
    void 앱도_본문에_함께_보낼_수_있다() throws Exception {
        App app = new App();
        expectOk(login(app, EMAIL, PASSWORD));
        Instant used = lastUsedAt();
        time.advance(Duration.ofHours(2));

        expectOk(app.post(REFRESH, body(Map.of("refreshToken", app.refreshToken(), "background", true))));
        assertThat(lastUsedAt()).isEqualTo(used);
    }

    @Test
    void 값이_없거나_거짓이면_사용_시각을_적는다() throws Exception {
        Web web = new Web();
        expectOk(login(web, EMAIL, PASSWORD));
        for (String body : List.of("{}", "{\"background\":false}")) {
            time.advance(Duration.ofHours(2));
            expectOk(web.post(REFRESH, body));
            assertThat(lastUsedAt()).isEqualTo(time.instant());
        }
        time.advance(Duration.ofHours(2));
        expectOk(web.refresh());
        assertThat(lastUsedAt()).isEqualTo(time.instant());
    }
}
