package com.gachibook.host.suspension;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import com.gachibook.support.HostApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** 활동 정지와 해제 (005 FR-003, research R5, R6) */
class HostSuspensionApiTest extends HostApiTestBase {

    private App host;
    private long id;
    private Staff staff;

    @BeforeEach
    void login() throws Exception {
        host = approvedHost(EMAIL, "흙과손");
        id = memberId(EMAIL);
        staff = staff(Role.OPERATIONS);
    }

    @Test
    void 정지하면_사유가_보이고_해제하면_없어진다() throws Exception {
        assertThat(expectOk(host.get(HOST_ME)).get("suspension").isNull()).isTrue();

        expectNull(suspend(staff, id, "  문의에 답하지 않음 "));

        JsonNode me = expectOk(host.get(HOST_ME));
        assertThat(me.get("status").asString()).isEqualTo("SUSPENDED");
        assertThat(me.get("suspension").propertyNames()).containsExactlyInAnyOrder("reason", "suspendedAt");
        assertThat(me.at("/suspension/reason").asString()).isEqualTo("문의에 답하지 않음");
        assertThat(me.at("/suspension/suspendedAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");

        time.advance(Duration.ofMinutes(3));
        expectNull(release(staff, id));

        me = expectOk(host.get(HOST_ME));
        assertThat(me.get("status").asString()).isEqualTo("ACTIVE");
        assertThat(me.get("suspension").isNull()).isTrue();
        JsonNode history = expectOk(staff.get(HOSTS + "/" + id)).get("suspensions");
        assertThat(history).hasSize(2);
        assertThat(history.at("/0/action").asString()).isEqualTo("RELEASED");
        assertThat(history.at("/0/reason").isNull()).isTrue();
        assertThat(history.at("/0/createdAt").asString()).isEqualTo("2027-01-05T12:03:00+09:00");
        assertThat(history.at("/1/action").asString()).isEqualTo("SUSPENDED");
        assertThat(history.at("/1/operatorName").asString()).isEqualTo("김운영");
        assertThat(jdbc.sql("select distinct operator_id from host_suspension").query(Long.class).list())
                .containsExactly(staff.id());
    }

    @Test
    void 다시_정지하면_마지막_사유가_보인다() throws Exception {
        expectNull(suspend(staff, id, "처음 사유"));
        expectNull(release(staff, id));
        expectNull(suspend(staff, id, "나중 사유"));

        assertThat(expectOk(host.get(HOST_ME)).at("/suspension/reason").asString()).isEqualTo("나중 사유");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "긴 사유"})
    void 사유가_없거나_길면_정지하지_않는다(String reason) throws Exception {
        String sent = "긴 사유".equals(reason) ? "가".repeat(501) : reason;

        JsonNode error = expectError(suspend(staff, id, sent), 400, "VALIDATION_FAILED");

        assertThat(error.at("/fieldErrors/0/field").asString()).isEqualTo("reason");
        assertThat(error.at("/fieldErrors/0/message").asString()).endsWith("오.");
        assertThat(count("host_suspension")).isZero();
        expectNull(suspend(staff, id, "가".repeat(500)));
    }

    @Test
    void 지금_상태에서_할_수_없으면_상태를_알려_준다() throws Exception {
        expectProcessed(release(staff, id), "ACTIVE");
        expectNull(suspend(staff, id, "사유"));
        expectProcessed(suspend(staff, id, "사유"), "SUSPENDED");
        setHostStatus(EMAIL, "RESIGNED");
        expectProcessed(suspend(staff, id, "사유"), "RESIGNED");
        expectProcessed(release(staff, id), "RESIGNED");
        assertThat(count("host_suspension")).isEqualTo(1);
    }

    @Test
    void 호스트가_아닌_회원은_정지할_수_없다() throws Exception {
        long guest = newMember("b@example.com").getId();

        expectError(suspend(staff, guest, "사유"), 404, "NOT_FOUND");
        expectError(release(staff, guest + 1000), 404, "NOT_FOUND");
    }

    // 정지가 호스트의 수정 때문에 막히면 안 됨 (research R5)
    @Test
    void 호스트가_프로필을_고치는_중이어도_정지된다() throws Exception {
        expectOk(host.put(PROFILE, body(profileForm(host))));
        expectNull(ConcurrentRequests.duringUncommitted(dataSource,
                Sql.of("update host set intro = '고친 소개', version = version + 1"), () -> suspend(staff, id, "사유")));

        assertThat(jdbc.sql("select intro || status from host").query(String.class).single())
                .isEqualTo("고친 소개SUSPENDED");
    }

    @Test
    void 동시에_정지하면_이력은_하나다() throws Exception {
        List<Integer> statuses = ConcurrentRequests.together(List.of(
                () -> suspend(staff, id, "사유 1").statusCode(), () -> suspend(staff, id, "사유 2").statusCode()));

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(count("host_suspension")).isEqualTo(1);
    }

    @Test
    void 정지_중에도_프로필과_활동명과_사진은_고칠_수_있다() throws Exception {
        suspended(EMAIL);

        setProfileImage(host, uploaded(host, "PROFILE"));
        Map<String, Object> form = profileForm(host);
        form.put("phone", "070-1234-5678");
        assertThat(expectOk(host.put(PROFILE, body(form))).get("phone").asString()).isEqualTo("07012345678");
        approved(nameRequested(host, "나무와손"));

        JsonNode me = expectOk(host.get(HOST_ME));
        assertThat(me.get("activityName").asString()).isEqualTo("나무와손");
        assertThat(me.get("status").asString()).isEqualTo("SUSPENDED");
    }

    @Test
    void 탈퇴_유예_중에도_정지되고_철회해도_그대로다() throws Exception {
        expectOk(withdraw(host));
        assertThat(expectOk(staff.get(HOSTS)).get("totalElements").asInt()).isEqualTo(1);

        expectNull(suspend(staff, id, "사유"));

        expectOk(cancelWithdrawal(host, EMAIL, PASSWORD));
        assertThat(expectOk(host.get(HOST_ME)).get("status").asString()).isEqualTo("SUSPENDED");
    }

    private void expectProcessed(HttpResponse<String> response, String current) {
        assertThat(expectError(response, 409, "ALREADY_PROCESSED").at("/details/currentStatus").asString())
                .isEqualTo(current);
    }
}
