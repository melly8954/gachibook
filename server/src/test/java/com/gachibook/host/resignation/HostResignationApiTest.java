package com.gachibook.host.resignation;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.HostApiTestBase;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 호스트 그만두기와 다시 입점 (005 FR-008, 수용 시나리오 7) */
class HostResignationApiTest extends HostApiTestBase {

    private App host;

    @BeforeEach
    void login() throws Exception {
        host = approvedHost(EMAIL, "흙과손");
    }

    @Test
    void 정지_중에는_그만둘_수_없다() throws Exception {
        suspended(EMAIL);

        JsonNode reasons = expectOk(host.get(RESIGNATION)).get("blockedReasons");
        assertThat(reasons).hasSize(1);
        assertThat(reasons.get(0).asString()).isEqualTo("SUSPENDED");
        JsonNode error = expectError(resign(host), 422, "HOST_RESIGN_BLOCKED");
        assertThat(error.at("/details/reasons")).isEqualTo(reasons);
        expectOk(host.get(HOST_ME));

        expectNull(release(staff(Role.OPERATIONS), memberId(EMAIL)));
        assertThat(expectOk(host.get(RESIGNATION)).get("blockedReasons")).isEmpty();
        expectNull(resign(host));
    }

    @Test
    void 그만두면_손님으로_남고_심사_중인_변경_요청이_없어진다() throws Exception {
        long review = nameRequested(host, "나무와손");

        expectNull(resign(host));

        expectError(host.get(HOST_ME), 403, "FORBIDDEN");
        expectError(host.get(PROFILE), 403, "FORBIDDEN");
        expectError(resign(host), 403, "FORBIDDEN");
        assertThat(expectOk(host.me()).get("host").asBoolean()).isFalse();
        expectError(staff(Role.OPERATIONS).get(REVIEWS + "/" + review), 404, "NOT_FOUND");
        App other = loggedIn("b@example.com");
        expectError(apply(other, "흙과손"), 422, "HOST_NAME_TAKEN");
        applied(other, "나무와손");
    }

    @Test
    void 다시_입점해_승인되면_이전_프로필이_사진까지_그대로다() throws Exception {
        long image = uploaded(host, "PROFILE");
        setProfileImage(host, image);
        expectNull(resign(host));

        JsonNode application = expectOk(host.get(APPLICATION));
        assertThat(application.get("state").asString()).isEqualTo("RESIGNED");
        assertThat(application.at("/content/activityName").asString()).isEqualTo("흙과손");
        assertThat(application.at("/content/intro").asString()).isEqualTo("흙으로 그릇을 만들어요.");

        time.advance(Duration.ofMinutes(5));
        long review = applied(host, "흙과손");
        assertThat(expectOk(staff(Role.OPERATIONS).get(REVIEWS + "/" + review)).get("returning").asBoolean()).isTrue();
        approved(review);

        assertThat(expectOk(host.get(PROFILE)).at("/profileImage/imageId").asLong()).isEqualTo(image);
        assertThat(expectOk(staff(Role.OPERATIONS).get(HOSTS + "/" + memberId(EMAIL))).get("approvedAt").asString())
                .isEqualTo("2027-01-05T12:05:00+09:00");
    }

    @Test
    void 다시_입점해_반려되면_신청했던_내용이_보이고_보관한_프로필은_그대로다() throws Exception {
        expectNull(resign(host));
        rejected(applied(host, "나무와손"), "사유");

        JsonNode application = expectOk(host.get(APPLICATION));
        assertThat(application.get("state").asString()).isEqualTo("REJECTED");
        assertThat(application.at("/content/activityName").asString()).isEqualTo("나무와손");
        assertThat(application.get("rejectReason").asString()).isEqualTo("사유");
        assertThat(jdbc.sql("select activity_name || status from host").query(String.class).single())
                .isEqualTo("흙과손RESIGNED");
    }

    @RepeatedTest(5)
    void 정지와_그만두기가_겹치면_하나만_처리된다() throws Exception {
        long id = memberId(EMAIL);
        Staff staff = staff(Role.OPERATIONS);

        List<Integer> statuses = ConcurrentRequests.together(List.of(
                () -> suspend(staff, id, "사유").statusCode(), () -> resign(host).statusCode()));

        boolean suspended = statuses.get(0) == 200;
        assertThat(statuses.get(0)).isIn(200, 409);
        assertThat(statuses.get(1)).isEqualTo(suspended ? 422 : 200);
        assertThat(jdbc.sql("select status from host").query(String.class).single())
                .isEqualTo(suspended ? "SUSPENDED" : "RESIGNED");
        assertThat(count("host_suspension")).isEqualTo(suspended ? 1 : 0);
    }
}
