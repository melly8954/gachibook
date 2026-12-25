package com.gachibook.host.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.HostApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class HostReviewApiTest extends HostApiTestBase {

    private App member;
    private Staff staff;

    @BeforeEach
    void login() throws Exception {
        member = loggedIn(EMAIL);
        staff = staff(Role.OPERATIONS);
    }

    @Test
    void 승인하면_다시_로그인하지_않아도_호스트다() throws Exception {
        long review = applied(member, "흙과손");

        expectNull(approve(staff, review, 0));

        JsonNode host = expectOk(member.get(HOST_ME));
        assertThat(host.get("activityName").asString()).isEqualTo("흙과손");
        assertThat(host.get("status").asString()).isEqualTo("ACTIVE");
        JsonNode me = expectOk(member.me());
        assertThat(me.get("host").asBoolean()).isTrue();
        assertThat(expectOk(member.put(ME, body(Map.of("name", "김가치", "phone", "010-1234-5678",
                "version", me.get("version").asLong())))).get("host").asBoolean()).isTrue();
        assertThat(expectOk(changePassword(member, PASSWORD, NEW_PASSWORD)).get("host").asBoolean()).isTrue();
        assertThat(jdbc.sql("select reviewed_by from host_review").query(Long.class).single()).isEqualTo(staff.id());
        assertThat(jdbc.sql("select reviewed_at is not null and approved_at = reviewed_at from host_review, host")
                .query(Boolean.class).single()).isTrue();
    }

    @Test
    void 상세에_신청한_내용이_보인다() throws Exception {
        long review = applied(member, "흙과손");

        JsonNode detail = detail(review);

        assertThat(detail.get("id").asLong()).isEqualTo(review);
        assertThat(detail.get("type").asString()).isEqualTo("ONBOARDING");
        assertThat(detail.get("status").asString()).isEqualTo("PENDING");
        assertThat(detail.get("memberId").asLong()).isEqualTo(memberId(EMAIL));
        assertThat(detail.get("memberName").asString()).isEqualTo("김가치");
        assertThat(detail.get("requestedAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
        assertThat(detail.get("rejectReason").isNull()).isTrue();
        assertThat(detail.get("version").asLong()).isZero();
        assertThat(detail.get("returning").asBoolean()).isFalse();
        assertThat(detail.at("/content/phone").asString()).isEqualTo("021234567");
        expectError(staff.get(REVIEWS + "/" + (review + 1)), 404, "NOT_FOUND");
    }

    @Test
    void 반려한_뒤_여러_번_다시_신청할_수_있다() throws Exception {
        for (int i = 1; i <= 3; i++) {
            long review = applied(member, "흙과손");
            expectNull(reject(staff, review, 0, "  사유 " + i + " "));

            assertThat(expectOk(member.get(APPLICATION)).get("rejectReason").asString()).isEqualTo("사유 " + i);
            assertThat(detail(review).get("status").asString()).isEqualTo("REJECTED");
            assertThat(detail(review).get("rejectReason").asString()).isEqualTo("사유 " + i);
            expectError(member.get(HOST_ME), 403, "FORBIDDEN");
        }
        approved(applied(member, "흙과손"));
        expectOk(member.get(HOST_ME));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "긴 사유"})
    void 반려_사유가_없거나_길면_거절한다(String reason) throws Exception {
        long review = applied(member, "흙과손");
        String sent = "긴 사유".equals(reason) ? "가".repeat(501) : reason;

        JsonNode error = expectError(reject(staff, review, 0, sent), 400, "VALIDATION_FAILED");

        assertThat(error.at("/fieldErrors/0/field").asString()).isEqualTo("reason");
        assertThat(error.at("/fieldErrors/0/message").asString()).endsWith("오.");
        assertThat(detail(review).get("status").asString()).isEqualTo("PENDING");
        expectNull(reject(staff, review, 0, "가".repeat(500)));
    }

    @Test
    void 이미_처리한_심사는_다시_처리할_수_없다() throws Exception {
        long approved = applied(member, "흙과손");
        expectNull(approve(staff, approved, 0));
        // 옛 버전이어도 이미 처리된 것을 먼저 알림
        expectProcessed(approve(staff, approved, 0), "APPROVED");
        expectProcessed(reject(staff, approved, 1, "사유"), "APPROVED");

        long rejected = applied(loggedIn("b@example.com"), "나무와손");
        expectNull(reject(staff, rejected, 0, "사유"));
        expectProcessed(approve(staff, rejected, 1), "REJECTED");
        expectError(approve(staff, rejected + 1, 0), 404, "NOT_FOUND");
        expectError(reject(staff, rejected + 1, 0, "사유"), 404, "NOT_FOUND");
    }

    @Test
    void 화면에서_본_뒤_바뀐_심사는_처리하지_않는다() throws Exception {
        long review = applied(member, "흙과손");
        jdbc.sql("update host_review set version = version + 1").update();

        expectError(approve(staff, review, 0), 409, "CONFLICT_MODIFIED");
        expectError(reject(staff, review, 0, "사유"), 409, "CONFLICT_MODIFIED");
        assertThat(expectError(staff.post(REVIEWS + "/" + review + "/approval", "{}"), 400, "VALIDATION_FAILED")
                .at("/fieldErrors/0/field").asString()).isEqualTo("version");
        expectNull(approve(staff, review, 1));
    }

    @Test
    void 다시_입점하면_같은_호스트를_되돌리고_승인일을_새로_적는다() throws Exception {
        expectNull(approve(staff, applied(member, "흙과손"), 0));
        long host = jdbc.sql("select id from host").query(Long.class).single();
        setHostStatus(EMAIL, "RESIGNED");
        time.advance(Duration.ofMinutes(5));

        long again = applied(member, "나무와손");
        assertThat(detail(again).get("returning").asBoolean()).isTrue();
        expectNull(approve(staff, again, 0));

        assertThat(expectOk(member.get(HOST_ME)).get("activityName").asString()).isEqualTo("나무와손");
        assertThat(jdbc.sql("select id from host where status = 'ACTIVE' and approved_at = '2027-01-05T03:05:00Z'")
                .query(Long.class).list()).containsExactly(host);
    }

    private JsonNode detail(long review) throws Exception {
        return expectOk(staff.get(REVIEWS + "/" + review));
    }

    private void expectProcessed(HttpResponse<String> response, String current) {
        assertThat(expectError(response, 409, "ALREADY_PROCESSED").at("/details/currentStatus").asString())
                .isEqualTo(current);
    }
}
