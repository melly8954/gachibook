package com.gachibook.host.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.HostApiTestBase;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

class HostApplicationApiTest extends HostApiTestBase {

    private App member;

    @BeforeEach
    void login() throws Exception {
        member = loggedIn(EMAIL);
    }

    @Test
    void 신청하면_심사_중이고_승인_전에는_호스트가_아니다() throws Exception {
        expectState(expectOk(member.get(APPLICATION)), "NONE");

        JsonNode created = expectCreated(apply(member, "  흙과   손 "));

        assertThat(expectOk(member.get(APPLICATION))).isEqualTo(created);
        expectState(created, "PENDING");
        assertThat(created.get("requestedAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
        JsonNode content = created.get("content");
        assertThat(content.propertyNames()).containsExactlyInAnyOrder("kind", "activityName", "intro", "phone",
                "businessName", "businessNumber");
        assertThat(content.get("kind").asString()).isEqualTo("BUSINESS");
        assertThat(content.get("activityName").asString()).isEqualTo("흙과 손");
        assertThat(content.get("intro").asString()).isEqualTo("흙으로 그릇을 만들어요.");
        assertThat(content.get("phone").asString()).isEqualTo("021234567");
        assertThat(content.get("businessName").asString()).isEqualTo("흙과손 공방");
        assertThat(content.get("businessNumber").asString()).isEqualTo("1234567890");
        expectError(member.get(HOST_ME), 403, "FORBIDDEN");
        assertThat(expectOk(member.me()).get("host").asBoolean()).isFalse();
    }

    @Test
    void 개인이면_사업자_정보를_저장하지_않는다() throws Exception {
        Map<String, Object> form = businessForm("흙과손");
        form.put("kind", "INDIVIDUAL");
        form.put("businessNumber", "틀린 번호");

        JsonNode content = expectCreated(member.post(APPLICATION, body(form))).get("content");

        assertThat(content.get("businessName").isNull()).isTrue();
        assertThat(content.get("businessNumber").isNull()).isTrue();
        form.remove("businessName");
        form.remove("businessNumber");
        form.put("activityName", "나무와손");
        expectCreated(loggedIn("b@example.com").post(APPLICATION, body(form)));
    }

    @ParameterizedTest
    @CsvSource({"kind,", "activityName,", "activityName, ' '", "activityName, 가*31", "intro,", "intro, ' '",
            "intro, 가*1001", "phone,", "phone, 02-12-3456", "businessName,", "businessName, ' '",
            "businessName, 가*101", "businessNumber,", "businessNumber, 123-45-6789"})
    void 규칙에_맞지_않는_칸을_알려_준다(String field, String value) throws Exception {
        Map<String, Object> form = businessForm("흙과손");
        form.put(field, value != null && value.startsWith("가*")
                ? "가".repeat(Integer.parseInt(value.substring(2))) : value);

        JsonNode errors = expectError(member.post(APPLICATION, body(form)), 400, "VALIDATION_FAILED")
                .get("fieldErrors");

        assertThat(errors.size()).isEqualTo(1);
        assertThat(errors.get(0).get("field").asString()).isEqualTo(field);
        assertThat(errors.get(0).get("message").asString()).contains("요.");
        assertThat(count("host_review")).isZero();
    }

    @Test
    void 칸마다_가장_긴_값을_받는다() throws Exception {
        Map<String, Object> form = businessForm("가".repeat(30));
        form.put("intro", "가".repeat(1000));
        form.put("businessName", "가".repeat(100));

        expectCreated(member.post(APPLICATION, body(form)));
    }

    @Test
    void 반려되면_사유와_신청한_내용이_보인다() throws Exception {
        rejected(applied(member, "흙과손"), "소개를 더 적어 주세요.");

        JsonNode application = expectOk(member.get(APPLICATION));

        expectState(application, "REJECTED");
        assertThat(application.at("/content/activityName").asString()).isEqualTo("흙과손");
        assertThat(application.get("rejectReason").asString()).isEqualTo("소개를 더 적어 주세요.");
        assertThat(application.get("requestedAt").isNull()).isFalse();
    }

    @Test
    void 심사_중이거나_호스트이면_신청할_수_없다() throws Exception {
        long review = applied(member, "흙과손");
        expectApplyDenied("PENDING");

        approved(review);
        expectState(expectOk(member.get(APPLICATION)), "APPROVED");
        expectApplyDenied("APPROVED");

        setHostStatus(EMAIL, "SUSPENDED");
        expectState(expectOk(member.get(APPLICATION)), "SUSPENDED");
        expectApplyDenied("SUSPENDED");
        assertThat(count("host_review")).isEqualTo(1);
    }

    @Test
    void 그만둔_호스트는_보관한_프로필로_다시_신청한다() throws Exception {
        approved(applied(member, "흙과손"));
        setHostStatus(EMAIL, "RESIGNED");

        JsonNode resigned = expectOk(member.get(APPLICATION));
        expectState(resigned, "RESIGNED");
        assertThat(resigned.at("/content/activityName").asString()).isEqualTo("흙과손");

        expectState(expectCreated(apply(member, "나무와손")), "PENDING");
        // 심사하는 동안에도 보관한 프로필은 그대로
        assertThat(jdbc.sql("select activity_name from host").query(String.class).single()).isEqualTo("흙과손");
    }

    private void expectApplyDenied(String state) throws Exception {
        assertThat(expectError(apply(member, "다른이름"), 409, "ALREADY_PROCESSED").at("/details/currentStatus")
                .asString()).isEqualTo(state);
    }

    // contracts/host-api.md 1장: 상태마다 채우는 칸
    private static void expectState(JsonNode application, String state) {
        assertThat(application.propertyNames())
                .containsExactlyInAnyOrder("state", "content", "requestedAt", "rejectReason");
        assertThat(application.get("state").asString()).isEqualTo(state);
        boolean reviewed = state.equals("PENDING") || state.equals("REJECTED");
        assertThat(application.get("content").isNull()).isEqualTo(!reviewed && !state.equals("RESIGNED"));
        assertThat(application.get("requestedAt").isNull()).isEqualTo(!reviewed);
        assertThat(application.get("rejectReason").isNull()).isEqualTo(!state.equals("REJECTED"));
    }
}
