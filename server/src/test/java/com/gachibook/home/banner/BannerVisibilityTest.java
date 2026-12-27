package com.gachibook.home.banner;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.home.HomeTestBase;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 배너의 노출. A-15의 상태와 홈의 결과가 같다 (010 시나리오 1, research R1) */
class BannerVisibilityTest extends HomeTestBase {

    @Test
    void 시작_정각부터_끝_정각_전까지_보인다() throws Exception {
        Instant start = time.instant().plus(Duration.ofMinutes(2));
        Instant end = start.plus(Duration.ofMinutes(3));
        Map<String, Object> form = with(with(bannerForm("NONE", null), "startsAt", start.toString()),
                "endsAt", end.toString());
        long id = createdBanner(form).get("id").asLong();

        time.setTo(start.minusMillis(1));
        expectBanner(id, "UPCOMING");
        time.setTo(start);
        expectBanner(id, "LIVE");
        time.setTo(end.minusMillis(1));
        expectBanner(id, "LIVE");
        time.setTo(end);
        expectBanner(id, "ENDED");
    }

    @Test
    void 프로그램이_안_보이면_숨기고_되돌리면_다시_보인다() throws Exception {
        App host = host();
        long program = published(host, fullForm());
        long category = programValue(program, "category_id", Long.class);
        long id = newBanner("PROGRAM", program);
        // 예약 가능한 일정은 보지 않음
        expectBanner(id, "LIVE");

        expectOk(unpublish(host, program));
        expectBanner(id, "TARGET_HIDDEN");
        expectOk(publish(host, program));
        expectBanner(id, "LIVE");

        hideByOperator(program, "신고");
        expectBanner(id, "TARGET_HIDDEN");
        change("update program set operator_hidden_reason = null, status = 'PUBLIC' where id = ?", program);
        expectBanner(id, "LIVE");

        hideCategory(category);
        expectBanner(id, "TARGET_HIDDEN");
        change("update category set hidden = false where id = ?", category);
        expectBanner(id, "LIVE");

        expectOk(unpublish(host, program));
        expectNull(delete(host, program));
        expectBanner(id, "TARGET_HIDDEN");
        assertThat(banner(id).at("/link/id").asLong()).isEqualTo(program);
        assertThat(banner(id).at("/link/visible").asBoolean()).isFalse();
    }

    @Test
    void 숨긴_카테고리로_연결한_배너는_보이지_않는다() throws Exception {
        long category = newCategory();
        long id = newBanner("CATEGORY", category);
        expectBanner(id, "LIVE");

        hideCategory(category);
        expectBanner(id, "TARGET_HIDDEN");
        change("update category set hidden = false where id = ?", category);
        expectBanner(id, "LIVE");
    }

    @Test
    void 손님이_볼_수_없는_공지로_연결한_배너는_보이지_않는다() throws Exception {
        long notice = publishedNotice();
        long id = newBanner("NOTICE", notice);
        expectBanner(id, "LIVE");

        change("update notice set status = 'HIDDEN' where id = ?", notice);
        expectBanner(id, "TARGET_HIDDEN");
        change("update notice set status = 'PUBLISHED' where id = ?", notice);
        expectBanner(id, "LIVE");
        change("update notice set audience = 'HOST' where id = ?", notice);
        expectBanner(id, "TARGET_HIDDEN");
    }

    @Test
    void 게시_예약한_공지의_배너는_게시_시각부터_보인다() throws Exception {
        Instant at = time.instant().plus(Duration.ofMinutes(5));
        long id = newBanner("NOTICE", newNotice("ALL", "PUBLISHED", at));
        expectBanner(id, "TARGET_HIDDEN");

        time.setTo(at);
        expectBanner(id, "LIVE");
        expectBanner(newBanner("NOTICE", newNotice("ALL", "DRAFT", null)), "TARGET_HIDDEN");
    }

    @Test
    void 기간_밖이면_대상이_안_보여도_기간의_상태다() throws Exception {
        long category = newCategory();
        long id = newBanner("CATEGORY", category);
        hideCategory(category);

        setPeriod("banner", id, Duration.ofDays(1), Duration.ofDays(2));
        expectBanner(id, "UPCOMING");
        setPeriod("banner", id, Duration.ofDays(-2), Duration.ofDays(-1));
        expectBanner(id, "ENDED");
    }
}
