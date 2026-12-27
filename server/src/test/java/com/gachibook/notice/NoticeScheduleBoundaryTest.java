package com.gachibook.notice;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static com.gachibook.notice.NoticeDisplayStatus.PUBLISHED;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import java.net.http.HttpResponse;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** 예약한 시각의 앞뒤와 겹친 요청 (010 research R3, 001 FR-022) */
class NoticeScheduleBoundaryTest extends NoticeTestBase {

    private static final Instant AT = NOW.plusSeconds(3600);

    @Test
    void 게시_시각_정각부터_보인다() throws Exception {
        long id = created(form(at(AT))).get("id").asLong();

        clock.setTo(AT.minusMillis(1));
        assertThat(titles(expectOk(get(GUEST)))).isEmpty();
        expectError(get(GUEST + "/" + id), 404, "NOT_FOUND");
        assertThat(titles(expectOk(get(HOST, bearer(MEMBER, HOST_ID))))).isEmpty();
        expectError(get(HOST + "/" + id, bearer(MEMBER, HOST_ID)), 404, "NOT_FOUND");
        assertThat(detail(id).get("status").asString()).isEqualTo("SCHEDULED");

        clock.setTo(AT);
        assertThat(titles(expectOk(get(GUEST)))).hasSize(1);
        expectOk(get(GUEST + "/" + id));
        assertThat(titles(expectOk(get(HOST, bearer(MEMBER, HOST_ID))))).hasSize(1);
        expectOk(get(HOST + "/" + id, bearer(MEMBER, HOST_ID)));
        assertThat(detail(id).get("status").asString()).isEqualTo("PUBLISHED");
    }

    // 시각만 지났으므로 화면에서 본 버전은 그대로다
    @Test
    void 양식을_연_사이_게시되면_게시_전에만_되는_처리를_거절한다() throws Exception {
        long id = created(form(at(AT))).get("id").asLong();
        clock.setTo(AT);

        expectProcessed(delete(id, 0), PUBLISHED);
        expectProcessed(update(id, form(at(AT.plusSeconds(60))), 0), PUBLISHED);
        expectProcessed(update(id, form(draft()), 0), PUBLISHED);
        expectOk(hide(id, 0));
    }

    @Test
    void 잠금을_기다리는_동안_게시되면_지우지_않는다() throws Exception {
        long id = created(form(at(AT))).get("id").asLong();

        HttpResponse<String> response = ConcurrentRequests.duringUncommitted(dataSource,
                Sql.of("select * from notice where id = " + id + " for update"),
                connection -> clock.setTo(AT), () -> delete(id, 0));

        expectProcessed(response, PUBLISHED);
    }

    @Test
    void 숨김과_수정이_겹치면_뒤의_요청을_거절한다() throws Exception {
        long id = published("공지");
        Sql hide = Sql.of("update notice set status = 'HIDDEN', version = version + 1 where id = " + id);

        HttpResponse<String> response = ConcurrentRequests.duringUncommitted(dataSource, hide,
                () -> update(id, form(null), 0));

        expectError(response, 409, "CONFLICT_MODIFIED");
        assertThat(detail(id).get("title").asString()).isEqualTo("공지");
        assertThat(detail(id).get("status").asString()).isEqualTo("HIDDEN");
    }

    @Test
    void 수정과_숨김이_겹쳐도_뒤의_요청을_거절한다() throws Exception {
        long id = published("공지");
        Sql edit = Sql.of("update notice set title = '고침', version = version + 1 where id = " + id);

        HttpResponse<String> response = ConcurrentRequests.duringUncommitted(dataSource, edit, () -> hide(id, 0));

        expectError(response, 409, "CONFLICT_MODIFIED");
        assertThat(detail(id).get("status").asString()).isEqualTo("PUBLISHED");
    }
}
