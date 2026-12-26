package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import com.gachibook.support.ProgramApiTestBase;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/** 호스트를 정지할 때의 프로그램 (005 FR-003, SC-002, 006 research R3) */
class HostSuspensionProgramTest extends ProgramApiTestBase {

    @Test
    void 정지하면_공개_프로그램이_모두_비공개가_되고_해제해도_비공개다() throws Exception {
        App host = host();
        List<Long> shown = List.of(published(host, fullForm()), published(host, fullForm()));
        long draft = created(host, titleOnly());
        long hidden = published(host, fullForm());
        expectOk(unpublish(host, hidden));
        App other = approvedHost("b@example.com", "나무와손");
        long others = published(other,
                with(fullForm(), "imageIds", List.of(newImage(memberId("b@example.com"), "PROGRAM"))));
        List<Long> versions = shown.stream().map(this::programVersion).toList();
        long draftVersion = programVersion(draft);
        long hiddenVersion = programVersion(hidden);
        time.advance(Duration.ofMinutes(1));

        suspended(EMAIL);

        for (int i = 0; i < shown.size(); i++) {
            assertThat(status(shown.get(i))).isEqualTo("PRIVATE");
            assertThat(programVersion(shown.get(i))).isEqualTo(versions.get(i) + 1);
            assertThat(programValue(shown.get(i), "updated_at", Timestamp.class).toInstant())
                    .isEqualTo(time.instant());
        }
        assertThat(status(draft)).isEqualTo("DRAFT");
        assertThat(programVersion(draft)).isEqualTo(draftVersion);
        assertThat(programVersion(hidden)).isEqualTo(hiddenVersion);
        assertThat(status(others)).isEqualTo("PUBLIC");

        expectNull(release(staff(Role.OPERATIONS), memberId(EMAIL)));
        assertThat(shown).allSatisfy(id -> assertThat(status(id)).isEqualTo("PRIVATE"));
        expectOk(publish(host, shown.getFirst()));
    }

    @Test
    void 공개하는_중이면_기다렸다가_비공개로_바꾼다() throws Exception {
        App host = host();
        long id = created(host, fullForm());
        Staff staff = staff(Role.OPERATIONS);
        long memberId = memberId(EMAIL);

        expectNull(ConcurrentRequests.duringUncommitted(dataSource, Sql.of("select * from member for share"),
                Sql.of("update program set status = 'PUBLIC', first_published_at = now(), version = version + 1"),
                () -> suspend(staff, memberId, "사유")));

        assertThat(status(id)).isEqualTo("PRIVATE");
    }

    @RepeatedTest(5)
    void 정지와_공개가_겹쳐도_정지된_호스트의_공개_프로그램은_없다() throws Exception {
        App host = host();
        long id = created(host, fullForm());
        long version = programVersion(id);
        Staff staff = staff(Role.OPERATIONS);
        long memberId = memberId(EMAIL);

        List<Integer> statuses = ConcurrentRequests.together(List.of(
                () -> suspend(staff, memberId, "사유").statusCode(),
                () -> publish(host, id, version).statusCode()));

        assertThat(statuses.getFirst()).isEqualTo(200);
        assertThat(statuses.getLast()).isIn(200, 422);
        assertThat(status(id)).isEqualTo(statuses.getLast() == 200 ? "PRIVATE" : "DRAFT");
    }

    private String status(long id) {
        return programValue(id, "status", String.class);
    }
}
