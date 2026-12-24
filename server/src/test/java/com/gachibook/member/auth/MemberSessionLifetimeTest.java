package com.gachibook.member.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.MemberApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MemberSessionLifetimeTest extends MemberApiTestBase {

    @BeforeEach
    void member() {
        newMember(EMAIL);
    }

    @Test
    void 접근_토큰은_10분_뒤에_끝나고_갱신하면_다시_된다() throws Exception {
        for (Client client : new Client[] {new Web(), new App()}) {
            expectOk(login(client, EMAIL, PASSWORD));
            time.advance(Duration.ofMinutes(10));
            expectOk(client.me());
            time.advance(Duration.ofSeconds(1));
            expectError(client.me(), 401, "UNAUTHENTICATED");
            expectOk(client.refresh());
            expectOk(client.me());
        }
    }

    @Test
    void 로그인_유지를_고르지_않은_웹은_24시간_쓰지_않으면_끝난다() throws Exception {
        Web web = new Web();
        expectOk(login(web, EMAIL, PASSWORD));
        for (int i = 0; i < 3; i++) {
            time.advance(Duration.ofHours(23));
            expectOk(web.refresh());
        }

        time.advance(Duration.ofHours(25));
        expectLoggedOut(web);
    }

    @Test
    void 로그인_유지를_고른_웹은_14일_쓰지_않으면_끝난다() throws Exception {
        Web web = new Web();
        expectOk(login(web, EMAIL, PASSWORD, true));
        for (int i = 0; i < 3; i++) {
            time.advance(Duration.ofDays(13));
            HttpResponse<String> refreshed = web.refresh();
            expectOk(refreshed);
            // 쿠키도 다시 14일
            assertThat(refreshed.headers().allValues("Set-Cookie")).filteredOn(cookie -> cookie.startsWith("gb_"))
                    .hasSize(2).allSatisfy(cookie -> assertThat(cookie).contains("Max-Age=1209600"));
        }

        time.advance(Duration.ofDays(15));
        expectLoggedOut(web);
    }

    @Test
    void 앱은_1년_뒤에도_유지된다() throws Exception {
        App app = new App();
        expectOk(login(app, EMAIL, PASSWORD));

        time.advance(Duration.ofDays(365));

        expectOk(app.refresh());
        expectOk(app.me());
    }

    @Test
    void 사용_시각은_1시간이_지났을_때만_새로_적는다() throws Exception {
        App app = new App();
        expectOk(login(app, EMAIL, PASSWORD));
        String first = lastUsed();

        time.advance(Duration.ofHours(1).minusSeconds(1));
        expectOk(app.refresh());
        expectOk(app.me());
        assertThat(lastUsed()).isEqualTo(first);

        time.advance(Duration.ofSeconds(1));
        expectOk(app.me());
        assertThat(lastUsed()).isNotEqualTo(first);
    }

    @Test
    void 로그아웃하면_그_기기만_끝난다() throws Exception {
        Web web = new Web();
        App app = new App();
        expectOk(login(web, EMAIL, PASSWORD));
        expectOk(login(app, EMAIL, PASSWORD));
        Web copied = web.copy();

        expectOk(web.logout());
        assertThat(web.cookieNames()).containsExactly("XSRF-TOKEN");
        // 남은 접근 토큰도 바로 막힘
        expectLoggedOut(copied);
        expectOk(app.me());

        expectOk(app.logout());
        expectLoggedOut(app);
        assertThat(count("member_session")).isZero();
        // 로그인하지 않았어도 성공
        expectOk(app.logout());
        expectOk(new Web().logout());
        expectOk(new App().logout());
    }

    @Test
    void 같은_브라우저에서_다시_로그인하면_이전_기록을_지운다() throws Exception {
        newMember("other@example.com");
        Web web = new Web();
        Web elsewhere = new Web();
        expectOk(login(elsewhere, EMAIL, PASSWORD));
        expectOk(login(web, EMAIL, PASSWORD));
        Web before = web.copy();

        // 실패한 로그인은 지금 로그인을 끝내지 않음
        expectError(login(web, "other@example.com", "Wrong-pass-1"), 422, "LOGIN_FAILED");
        expectOk(web.me());
        expectOk(login(web, "other@example.com", PASSWORD));

        expectLoggedOut(before);
        expectOk(elsewhere.me());
        assertThat(expectOk(web.me()).get("email").asString()).isEqualTo("other@example.com");
        assertThat(count("member_session")).isEqualTo(2);
    }

    @Test
    void 활성_회원이_아니거나_세대_번호가_다르면_로그인이_끝난다() throws Exception {
        Web web = new Web();
        App app = new App();
        expectOk(login(web, EMAIL, PASSWORD));
        expectOk(login(app, EMAIL, PASSWORD));

        jdbc.sql("""
                update member set status = 'WITHDRAWING', withdrawn_at = now(),
                                  deletion_scheduled_at = now() + interval '7 days'""").update();
        expectLoggedOut(web);
        expectLoggedOut(app);

        jdbc.sql("""
                update member set status = 'ACTIVE', withdrawn_at = null, deletion_scheduled_at = null,
                                  session_epoch = session_epoch + 1""").update();
        expectLoggedOut(web);
        expectLoggedOut(app);
        expectOk(login(app, EMAIL, PASSWORD));
        expectOk(app.me());
    }

    private String lastUsed() {
        return jdbc.sql("select last_used_at::text from member_session").query(String.class).single();
    }
}
