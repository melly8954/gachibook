package com.gachibook.host.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import com.gachibook.support.HostApiTestBase;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/** 신청과 심사가 겹치는 경우 (001 FR-022, 005 research R5) */
class HostReviewConcurrencyTest extends HostApiTestBase {

    private static final Sql LOCK_MEMBERS = Sql.of("select * from member for update");

    @Test
    void 같은_회원이_동시에_신청하면_하나만_받는다() throws Exception {
        App member = loggedIn(EMAIL);

        assertThat(whileLocked(() -> apply(member, "흙과손"), () -> apply(member, "나무와손")))
                .containsExactlyInAnyOrder(201, 409);
        assertThat(count("host_review")).isEqualTo(1);
        assertThat(count("host_name")).isEqualTo(1);
    }

    @RepeatedTest(5)
    void 두_회원이_같은_이름을_동시에_신청하면_하나만_받는다() throws Exception {
        App first = loggedIn("a@example.com");
        App second = loggedIn("b@example.com");

        assertThat(whileLocked(() -> apply(first, "흙과 손"), () -> apply(second, "흙과손")))
                .containsExactlyInAnyOrder(201, 422);
        assertThat(count("host_review")).isEqualTo(1);
    }

    // 서비스의 확인을 통과한 뒤 DB 제약에 걸리는 경우
    @Test
    void 등록하는_순간_다른_회원이_먼저_등록하면_거절한다() throws Exception {
        App member = loggedIn("a@example.com");
        long other = newMember("b@example.com").getId();

        expectError(ConcurrentRequests.duringUncommitted(dataSource,
                Sql.of("insert into host_name (name_key, member_id) values ('흙과손', " + other + ")"),
                () -> apply(member, "흙과 손")), 422, "HOST_NAME_TAKEN");
        assertThat(count("host_review")).isZero();
    }

    @Test
    void 승인과_반려를_동시에_하면_하나만_처리한다() throws Exception {
        App member = loggedIn(EMAIL);
        long review = applied(member, "흙과손");
        Staff first = staff(Role.OPERATIONS);
        Staff second = staff(Role.SUPER_ADMIN);

        List<Integer> statuses = whileLocked(() -> approve(first, review, 0), () -> reject(second, review, 0, "사유"));

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        boolean approved = statuses.getFirst() == 200;
        assertThat(jdbc.sql("select status from host_review").query(String.class).single())
                .isEqualTo(approved ? "APPROVED" : "REJECTED");
        assertThat(count("host")).isEqualTo(approved ? 1 : 0);
        assertThat(count("host_name")).isEqualTo(approved ? 1 : 0);
    }

    @RepeatedTest(3)
    void 신청과_탈퇴가_겹쳐도_탈퇴한_회원의_요청은_남지_않는다() throws Exception {
        App member = loggedIn(EMAIL);

        List<Integer> statuses = whileLocked(() -> apply(member, "흙과손"), () -> withdraw(member));

        assertThat(statuses.get(0)).isIn(201, 401);
        assertThat(statuses.get(1)).isEqualTo(200);
        assertThat(count("host_review")).isZero();
        assertThat(count("host_name")).isZero();
    }

    @Test
    void 탈퇴한_뒤에_처리되는_신청은_받지_않는다() throws Exception {
        App member = loggedIn(EMAIL);
        Sql withdrawn = Sql.of("""
                update member set status = 'WITHDRAWING', withdrawn_at = now(),
                                  deletion_scheduled_at = now() + interval '7 days', version = version + 1""");

        expectError(ConcurrentRequests.duringUncommitted(dataSource, withdrawn, () -> apply(member, "흙과손")),
                401, "UNAUTHENTICATED");
        assertThat(count("host_review")).isZero();
        assertThat(count("host_name")).isZero();
    }

    // 회원 행에서 두 요청이 만나게 함
    @SafeVarargs
    private List<Integer> whileLocked(Callable<HttpResponse<String>>... requests) throws Exception {
        List<HttpResponse<String>> responses = ConcurrentRequests.duringUncommitted(dataSource, LOCK_MEMBERS,
                connection -> {
                    try {
                        // 나머지 요청도 잠금을 기다릴 시간. 늦어도 결과는 같고 겹치는 정도만 줄어듦
                        Thread.sleep(300);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }, () -> ConcurrentRequests.together(List.of(requests)));
        return responses.stream().map(HttpResponse::statusCode).toList();
    }
}
