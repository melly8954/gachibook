package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import com.gachibook.support.ProgramApiTestBase;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 활동 중인 호스트만 하는 일 (005 FR-003, 006 research R3) */
class ProgramHostStatusTest extends ProgramApiTestBase {

    @Test
    void 정지_중에는_등록_복제_공개를_할_수_없다() throws Exception {
        App host = host();
        long id = created(host, fullForm());
        setHostStatus(EMAIL, "SUSPENDED");

        expectError(create(host, titleOnly()), 422, "HOST_SUSPENDED");
        expectError(copy(host, id), 422, "HOST_SUSPENDED");
        // 호스트 상태를 버전보다 먼저 확인
        expectError(publish(host, id, 99), 422, "HOST_SUSPENDED");
        assertThat(count("program")).isEqualTo(1);
        // 없는 프로그램은 호스트 상태보다 먼저 확인
        expectError(copy(host, 0), 404, "NOT_FOUND");
        expectError(publish(host, 0, 0), 404, "NOT_FOUND");
    }

    @Test
    void 정지_중에도_수정_비공개_삭제는_할_수_있다() throws Exception {
        App host = host();
        Map<String, Object> form = fullForm();
        long id = published(host, form);
        setHostStatus(EMAIL, "SUSPENDED");

        expectOk(update(host, id, with(form, "roadAddress", SEJONG)));
        expectOk(unpublish(host, id));
        expectNull(delete(host, id));
    }

    @Test
    void 등록을_기다리는_사이_탈퇴하면_로그인하지_않은_것으로_답한다() throws Exception {
        App host = host();
        Sql withdrawn = Sql.of("""
                update member set status = 'WITHDRAWING', withdrawn_at = now(),
                                  deletion_scheduled_at = now() + interval '7 days', version = version + 1""");

        expectError(ConcurrentRequests.duringUncommitted(dataSource, withdrawn, () -> create(host, titleOnly())),
                401, "UNAUTHENTICATED");
        assertThat(count("program")).isZero();
    }

    @Test
    void 등록을_기다리는_사이_그만두거나_정지되면_거절한다() throws Exception {
        App host = host();
        Sql lockMember = Sql.of("select * from member for update");

        expectError(ConcurrentRequests.duringUncommitted(dataSource, lockMember,
                Sql.of("update host set status = 'RESIGNED'"), () -> create(host, titleOnly())), 403, "FORBIDDEN");
        setHostStatus(EMAIL, "ACTIVE");
        expectError(ConcurrentRequests.duringUncommitted(dataSource, lockMember,
                Sql.of("update host set status = 'SUSPENDED'"), () -> create(host, titleOnly())),
                422, "HOST_SUSPENDED");
        assertThat(count("program")).isZero();
    }
}
