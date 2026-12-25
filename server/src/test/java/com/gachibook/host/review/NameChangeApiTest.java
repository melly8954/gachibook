package com.gachibook.host.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.HostApiTestBase;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** 활동명 변경 (005 FR-006, research R3, R4) */
class NameChangeApiTest extends HostApiTestBase {

    private App host;
    private App other;

    @BeforeEach
    void login() throws Exception {
        host = approvedHost("a@example.com", "흙과손");
        other = loggedIn("b@example.com");
    }

    @Test
    void 승인하면_새_이름으로_바뀌고_이전_이름이_풀린다() throws Exception {
        JsonNode requested = expectOk(requestName(host, " 나무와  손 "));

        assertThat(requested.get("activityName").asString()).isEqualTo("흙과손");
        assertThat(requested.at("/nameRequest/activityName").asString()).isEqualTo("나무와 손");
        assertThat(requested.at("/nameRequest/status").asString()).isEqualTo("PENDING");
        assertThat(requested.at("/nameRequest/rejectReason").isNull()).isTrue();
        assertThat(requested.at("/nameRequest/requestedAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
        expectError(apply(other, "흙과손"), 422, "HOST_NAME_TAKEN");
        expectError(apply(other, "나무와손"), 422, "HOST_NAME_TAKEN");

        long review = lastReview();
        JsonNode detail = detail(review);
        assertThat(detail.get("type").asString()).isEqualTo("NAME_CHANGE");
        assertThat(detail.get("activityName").asString()).isEqualTo("나무와 손");
        assertThat(detail.get("previousActivityName").asString()).isEqualTo("흙과손");
        assertThat(detail.get("nameHistory")).isEmpty();
        assertThat(detail.get("content").isNull()).isTrue();
        assertThat(detail.get("returning").isNull()).isTrue();
        time.advance(Duration.ofMinutes(5));
        approved(review);

        JsonNode profile = expectOk(host.get(PROFILE));
        assertThat(profile.get("activityName").asString()).isEqualTo("나무와 손");
        assertThat(profile.get("intro").asString()).isEqualTo("흙으로 그릇을 만들어요.");
        assertThat(profile.get("nameRequest").isNull()).isTrue();
        JsonNode history = detail(nameRequested(host, "셋째이름")).get("nameHistory");
        assertThat(history).hasSize(1);
        assertThat(history.get(0).propertyNames()).containsExactlyInAnyOrder("previousActivityName", "activityName",
                "operatorName", "reviewedAt");
        assertThat(history.at("/0/previousActivityName").asString()).isEqualTo("흙과손");
        assertThat(history.at("/0/activityName").asString()).isEqualTo("나무와 손");
        assertThat(history.at("/0/operatorName").asString()).isEqualTo("김운영");
        assertThat(history.at("/0/reviewedAt").asString()).isEqualTo("2027-01-05T12:05:00+09:00");
        applied(other, "흙과손");
    }

    @Test
    void 다시_요청하면_마지막_요청만_남고_이전에_요청한_이름이_풀린다() throws Exception {
        long review = nameRequested(host, "나무와손");
        time.advance(Duration.ofMinutes(1));

        assertThat(nameRequested(host, "유리와손")).isEqualTo(review);

        JsonNode list = expectOk(staff(Role.OPERATIONS).get(REVIEWS));
        assertThat(list.get("totalElements").asInt()).isEqualTo(1);
        assertThat(list.at("/items/0/activityName").asString()).isEqualTo("유리와손");
        assertThat(list.at("/items/0/previousActivityName").asString()).isEqualTo("흙과손");
        assertThat(list.at("/items/0/requestedAt").asString()).isEqualTo("2027-01-05T12:01:00+09:00");
        expectError(apply(other, "유리와손"), 422, "HOST_NAME_TAKEN");
        applied(other, "나무와손");
    }

    @Test
    void 반려하면_사유가_보이고_요청한_이름이_풀린다() throws Exception {
        rejected(nameRequested(host, "나무와손"), "브랜드 이름과 같아요.");

        JsonNode profile = expectOk(host.get(PROFILE));
        assertThat(profile.get("activityName").asString()).isEqualTo("흙과손");
        assertThat(profile.at("/nameRequest/status").asString()).isEqualTo("REJECTED");
        assertThat(profile.at("/nameRequest/activityName").asString()).isEqualTo("나무와손");
        assertThat(profile.at("/nameRequest/rejectReason").asString()).isEqualTo("브랜드 이름과 같아요.");
        expectError(apply(other, "흙과손"), 422, "HOST_NAME_TAKEN");
        applied(other, "나무와손");
        nameRequested(host, "유리와손");
    }

    @ParameterizedTest
    @ValueSource(strings = {"흙과손", " 흙과손 ", "", "가나다라마바사아자차카타파하가나다라마바사아자차카타파하가나다"})
    void 지금과_같거나_쓸_수_없는_이름은_거절한다(String name) throws Exception {
        JsonNode error = expectError(requestName(host, name), 400, "VALIDATION_FAILED");

        assertThat(error.at("/fieldErrors/0/field").asString()).isEqualTo("activityName");
        assertThat(count("host_review")).isEqualTo(1);
    }

    @Test
    void 다른_회원의_이름은_요청할_수_없다() throws Exception {
        applied(other, "나무와손");

        expectError(requestName(host, "나무와 손"), 422, "HOST_NAME_TAKEN");
        assertThat(expectOk(host.get(PROFILE)).get("nameRequest").isNull()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void 띄어쓰기만_바꾼_요청도_받고_처리한_뒤에도_이름을_지킨다(boolean approve) throws Exception {
        long review = nameRequested(host, "흙과 손");
        if (approve) {
            approved(review);
        } else {
            rejected(review, "사유");
        }

        assertThat(expectOk(host.get(PROFILE)).get("activityName").asString()).isEqualTo(approve ? "흙과 손" : "흙과손");
        expectError(apply(other, "흙과손"), 422, "HOST_NAME_TAKEN");
        assertThat(count("host_name")).isEqualTo(1);
    }

    @Test
    void 띄어쓰기만_바꾼_요청을_다른_이름으로_바꿔도_지금_이름은_남는다() throws Exception {
        nameRequested(host, "흙과 손");
        nameRequested(host, "나무와손");

        expectError(apply(other, "흙과손"), 422, "HOST_NAME_TAKEN");
        expectError(apply(other, "나무와손"), 422, "HOST_NAME_TAKEN");
    }

    @Test
    void 운영자가_본_뒤_다시_요청된_이름은_승인되지_않는다() throws Exception {
        long review = nameRequested(host, "나무와손");
        long seen = version(review);
        nameRequested(host, "유리와손");
        Staff staff = staff(Role.OPERATIONS);

        expectError(approve(staff, review, seen), 409, "CONFLICT_MODIFIED");
        expectError(reject(staff, review, seen, "사유"), 409, "CONFLICT_MODIFIED");

        assertThat(expectOk(host.get(PROFILE)).get("activityName").asString()).isEqualTo("흙과손");
        approved(review);
        assertThat(expectOk(host.get(PROFILE)).get("activityName").asString()).isEqualTo("유리와손");
    }

    @RepeatedTest(5)
    void 심사_중인_이름을_서로_맞바꿔_동시에_요청해도_이름마다_주인은_하나다() throws Exception {
        App second = approvedHost("c@example.com", "돌과손");
        nameRequested(host, "나무와손");
        nameRequested(second, "유리와손");

        List<Integer> statuses = ConcurrentRequests.together(List.of(
                () -> requestName(host, "유리와손").statusCode(), () -> requestName(second, "나무와손").statusCode()));

        assertThat(statuses).allMatch(status -> status == 200 || status == 422);
        // 등록된 이름과 심사 중인 이름이 어긋나지 않음
        assertThat(jdbc.sql("select name_key || member_id from host_name order by 1").query(String.class).list())
                .isEqualTo(jdbc.sql("""
                        select activity_name || member_id from host
                        union all select activity_name || member_id from host_review where status = 'PENDING'
                        order by 1""").query(String.class).list());
    }

    @Test
    void 탈퇴하면_변경_요청도_취소되고_철회해도_되살아나지_않는다() throws Exception {
        long review = nameRequested(host, "나무와손");
        expectOk(withdraw(host));

        expectError(staff(Role.OPERATIONS).get(REVIEWS + "/" + review), 404, "NOT_FOUND");
        applied(other, "나무와손");
        expectOk(cancelWithdrawal(host, "a@example.com", PASSWORD));
        JsonNode profile = expectOk(host.get(PROFILE));
        assertThat(profile.get("activityName").asString()).isEqualTo("흙과손");
        assertThat(profile.get("nameRequest").isNull()).isTrue();
    }

    private long lastReview() {
        return jdbc.sql("select max(id) from host_review").query(Long.class).single();
    }

    private JsonNode detail(long review) throws Exception {
        return expectOk(staff(Role.OPERATIONS).get(REVIEWS + "/" + review));
    }
}
