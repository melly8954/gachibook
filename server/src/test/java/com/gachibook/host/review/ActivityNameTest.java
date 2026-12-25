package com.gachibook.host.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.HostApiTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 활동명의 중복 (005 FR-001, research R3) */
class ActivityNameTest extends HostApiTestBase {

    private App first;
    private App second;

    @BeforeEach
    void login() throws Exception {
        first = loggedIn("a@example.com");
        second = loggedIn("b@example.com");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Clay 손", "clay손", " CLAY  손 ", "C l a y 손"})
    void 심사_중인_이름과_같으면_거절한다(String name) throws Exception {
        applied(first, "Clay 손");

        expectError(apply(second, name), 422, "HOST_NAME_TAKEN");
        assertThat(count("host_review")).isEqualTo(1);
        applied(second, "Clay 발");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ACTIVE", "SUSPENDED", "RESIGNED"})
    void 호스트의_이름은_정지하거나_그만둬도_쓸_수_없다(String status) throws Exception {
        approved(applied(first, "흙과 손"));
        setHostStatus("a@example.com", status);

        expectError(apply(second, "흙과손"), 422, "HOST_NAME_TAKEN");
    }

    @Test
    void 반려된_이름은_다른_회원이_쓸_수_있다() throws Exception {
        rejected(applied(first, "흙과손"), "사유");

        applied(second, "흙과손");
        expectError(apply(first, "흙과손"), 422, "HOST_NAME_TAKEN");
    }

    @Test
    void 같은_이름으로_다시_입점해도_이름을_지킨다() throws Exception {
        approved(applied(first, "흙과 손"));
        setHostStatus("a@example.com", "RESIGNED");

        // 반려돼도 보관한 프로필의 이름은 풀리지 않음
        rejected(applied(first, "흙과손"), "사유");
        expectError(apply(second, "흙과손"), 422, "HOST_NAME_TAKEN");

        approved(applied(first, "흙과손"));
        expectError(apply(second, "흙과 손"), 422, "HOST_NAME_TAKEN");
        assertThat(count("host_name")).isEqualTo(1);
    }

    @Test
    void 다른_이름으로_다시_입점하면_이전_이름이_풀린다() throws Exception {
        approved(applied(first, "흙과손"));
        setHostStatus("a@example.com", "RESIGNED");
        long review = applied(first, "나무와손");
        expectError(apply(second, "흙과손"), 422, "HOST_NAME_TAKEN");
        expectError(apply(second, "나무와손"), 422, "HOST_NAME_TAKEN");

        approved(review);

        expectError(apply(second, "나무와손"), 422, "HOST_NAME_TAKEN");
        applied(second, "흙과손");
    }
}
