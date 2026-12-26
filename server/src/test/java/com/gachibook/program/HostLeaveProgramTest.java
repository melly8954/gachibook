package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import com.gachibook.support.ProgramApiTestBase;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 공개 프로그램이 있는 호스트의 탈퇴와 그만두기 (004 FR-004, 005 FR-008, 006 research R3) */
class HostLeaveProgramTest extends ProgramApiTestBase {

    // 공개를 저장했지만 아직 커밋하지 않은 상황
    private static final Sql PUBLISHING = Sql.of("select * from member for share");
    private static final Sql PUBLISHED =
            Sql.of("update program set status = 'PUBLIC', first_published_at = now(), version = version + 1");

    private App host;

    @BeforeEach
    void login() throws Exception {
        host = host();
    }

    @Test
    void 공개_프로그램이_있으면_탈퇴할_수_없다() throws Exception {
        long id = published(host, fullForm());
        long review = nameRequested(host, "나무와손");

        assertThat(reasons(expectError(withdraw(host), 422, "MEMBER_WITHDRAWAL_BLOCKED")))
                .containsExactly("PUBLIC_PROGRAM");
        assertThat(memberStatus()).isEqualTo("ACTIVE");
        assertThat(jdbc.sql("select id from host_review where status = 'PENDING'").query(Long.class).list())
                .containsExactly(review);
        expectOk(host.me());

        expectOk(unpublish(host, id));
        expectOk(withdraw(host));
        assertThat(memberStatus()).isEqualTo("WITHDRAWING");
    }

    @Test
    void 공개_프로그램이_있으면_그만둘_수_없다() throws Exception {
        long id = published(host, fullForm());

        JsonNode blocked = expectOk(host.get(RESIGNATION)).get("blockedReasons");
        assertThat(blocked.valueStream().map(JsonNode::asString)).containsExactly("PUBLIC_PROGRAM");
        assertThat(reasons(expectError(resign(host), 422, "HOST_RESIGN_BLOCKED"))).containsExactly("PUBLIC_PROGRAM");
        assertThat(hostStatus()).isEqualTo("ACTIVE");

        expectOk(unpublish(host, id));
        assertThat(expectOk(host.get(RESIGNATION)).get("blockedReasons")).isEmpty();
        expectNull(resign(host));
    }

    @Test
    void 남의_공개_프로그램과_작성_중_프로그램은_막지_않는다() throws Exception {
        created(host, titleOnly());
        App other = approvedHost("b@example.com", "나무와손");
        published(other, with(fullForm(), "imageIds", List.of(newImage(memberId("b@example.com"), "PROGRAM"))));

        expectNull(resign(host));
        expectOk(withdraw(host));
        // 손님도 같은 길로 탈퇴함
        expectOk(withdraw(loggedIn("c@example.com")));
    }

    @Test
    void 공개하는_중이면_기다렸다가_거절한다() throws Exception {
        created(host, fullForm());
        expectError(ConcurrentRequests.duringUncommitted(dataSource, PUBLISHING, PUBLISHED, () -> withdraw(host)),
                422, "MEMBER_WITHDRAWAL_BLOCKED");

        jdbc.sql("update program set status = 'PRIVATE'").update();
        expectError(ConcurrentRequests.duringUncommitted(dataSource, PUBLISHING, PUBLISHED, () -> resign(host)),
                422, "HOST_RESIGN_BLOCKED");
    }

    @RepeatedTest(5)
    void 공개와_탈퇴가_겹치면_하나만_된다() throws Exception {
        expectOnlyOne(leaving -> withdraw(leaving));
    }

    @RepeatedTest(5)
    void 공개와_그만두기가_겹치면_하나만_된다() throws Exception {
        expectOnlyOne(leaving -> resign(leaving));
    }

    @FunctionalInterface
    private interface Leave {

        HttpResponse<String> by(App host) throws Exception;
    }

    private void expectOnlyOne(Leave leave) throws Exception {
        long id = created(host, fullForm());
        long version = programVersion(id);

        List<Integer> statuses = ConcurrentRequests.together(List.of(() -> leave.by(host).statusCode(),
                () -> publish(host, id, version).statusCode()));

        boolean left = statuses.getFirst() == 200;
        assertThat(statuses.getFirst()).isIn(200, 422);
        if (left) {
            assertThat(statuses.getLast()).isIn(401, 403);
        } else {
            assertThat(statuses.getLast()).isEqualTo(200);
        }
        assertThat(programValue(id, "status", String.class)).isEqualTo(left ? "DRAFT" : "PUBLIC");
    }

    private static List<String> reasons(JsonNode error) {
        return error.at("/details/reasons").valueStream().map(JsonNode::asString).toList();
    }

    private String memberStatus() {
        return jdbc.sql("select status from member").query(String.class).single();
    }

    private String hostStatus() {
        return jdbc.sql("select status from host").query(String.class).single();
    }
}
