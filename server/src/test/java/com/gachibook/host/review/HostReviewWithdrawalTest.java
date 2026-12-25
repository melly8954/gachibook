package com.gachibook.host.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.member.withdrawal.MemberPurgeJob;
import com.gachibook.support.HostApiTestBase;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 회원의 탈퇴와 호스트 데이터 (005 FR-002, FR-008, research R4) */
class HostReviewWithdrawalTest extends HostApiTestBase {

    @Autowired
    MemberPurgeJob job;

    @Test
    void 심사_중에_탈퇴하면_요청이_취소되고_철회해도_되살아나지_않는다() throws Exception {
        App member = loggedIn(EMAIL);
        long review = applied(member, "흙과손");
        Staff staff = staff(Role.OPERATIONS);

        expectOk(withdraw(member));

        assertThat(expectOk(staff.get(REVIEWS + "?status=ALL")).get("totalElements").asInt()).isZero();
        assertThat(expectOk(staff.get(REVIEWS + "/pending-count")).get("count").asInt()).isZero();
        expectError(staff.get(REVIEWS + "/" + review), 404, "NOT_FOUND");
        expectError(approve(staff, review, 0), 404, "NOT_FOUND");
        applied(loggedIn("b@example.com"), "흙과손");

        expectOk(cancelWithdrawal(member, EMAIL, PASSWORD));
        assertThat(expectOk(member.get(APPLICATION)).get("state").asString()).isEqualTo("NONE");
        applied(member, "나무와손");
    }

    @Test
    void 다시_입점을_심사하는_중에_탈퇴해도_호스트의_이름은_남는다() throws Exception {
        App member = approvedHost(EMAIL, "흙과손");
        setHostStatus(EMAIL, "RESIGNED");
        applied(member, "나무와손");

        expectOk(withdraw(member));

        assertThat(jdbc.sql("select name_key from host_name").query(String.class).list()).containsExactly("흙과손");
        expectOk(cancelWithdrawal(member, EMAIL, PASSWORD));
        assertThat(expectOk(member.get(APPLICATION)).get("state").asString()).isEqualTo("RESIGNED");
    }

    @Test
    void 탈퇴를_철회하면_호스트로_돌아온다() throws Exception {
        App member = approvedHost(EMAIL, "흙과손");
        expectOk(withdraw(member));
        expectError(member.get(HOST_ME), 401, "UNAUTHENTICATED");

        expectOk(cancelWithdrawal(member, EMAIL, PASSWORD));

        expectOk(member.get(HOST_ME));
    }

    @Test
    void 칠_일이_지나면_그_회원의_호스트_데이터만_지운다() throws Exception {
        App member = loggedIn(EMAIL);
        rejected(applied(member, "반려된이름"), "사유");
        approved(applied(member, "흙과손"));
        approvedHost("b@example.com", "나무와손");
        expectOk(withdraw(member));

        time.advance(Duration.ofDays(7));
        job.run();

        long other = memberId("b@example.com");
        for (String table : new String[] {"host", "host_review", "host_name"}) {
            assertThat(jdbc.sql("select member_id from " + table).query(Long.class).list()).as(table)
                    .containsExactly(other);
        }
        assertThat(jdbc.sql("select count(*) from member where status = 'DELETED'").query(Integer.class).single())
                .isEqualTo(1);
        applied(loggedIn("c@example.com"), "흙과손");
    }
}
