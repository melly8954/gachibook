package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.NotificationApiTestBase;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** 운영자의 비공개와 해제를 호스트에게 알림 (011 FR-001, 009 FR-001) */
class ProgramHidingNotificationTest extends NotificationApiTestBase {

    private static final String TITLE = "4주 도자기 정규반";

    private App host;
    private Staff staff;
    private long program;

    @BeforeEach
    void data() throws Exception {
        host = host();
        staff = staff(Role.OPERATIONS);
        program = published(host, with(fullForm(), "title", TITLE));
        clearNotifications();
    }

    @Test
    void 비공개는_사유와_함께_해제는_안내와_함께_알린다() throws Exception {
        expectNull(hide(staff, program, "  사진이 규정에 맞지 않음 "));
        expectOnly("PROGRAM_HIDDEN", "운영자가 " + TITLE + " 프로그램을 비공개했어요.", "사진이 규정에 맞지 않음");
        assertThat(expectOk(host.get(HOST_NOTIFICATIONS)).at("/items/0/kind").asString()).isEqualTo("PROGRAM_HIDDEN");
        assertThat(expectOk(host.get(NOTIFICATIONS)).get("items")).isEmpty();

        clearNotifications();
        expectNull(releaseHiding(staff, program));
        expectOnly("PROGRAM_HIDING_RELEASED", TITLE + " 프로그램의 운영자 비공개가 해제됐어요.",
                "다시 공개하면 손님에게 보여요.");
    }

    @Test
    void 거절된_처리는_알리지_않는다() throws Exception {
        expectError(releaseHiding(staff, program), 409, "ALREADY_PROCESSED");
        expectInvalid(hide(staff, program, " "), "reason");
        assertThat(count("notification")).isZero();

        expectNull(hide(staff, program, "처음 사유"));
        expectError(hide(staff, program, "다른 사유"), 409, "ALREADY_PROCESSED");
        assertThat(kindsOf(EMAIL)).containsExactly("PROGRAM_HIDDEN");
    }

    @Test
    void 알림을_저장하지_못하면_비공개도_되돌린다() throws Exception {
        jdbc.sql("alter table notification add constraint test_reject check (kind <> 'PROGRAM_HIDDEN')").update();
        try {
            assertThat(hide(staff, program, "사유").statusCode()).isEqualTo(500);
        } finally {
            jdbc.sql("alter table notification drop constraint test_reject").update();
        }

        assertThat(programValue(program, "status", String.class)).isEqualTo("PUBLIC");
        assertThat(count("notification")).isZero();
    }

    // 정지는 회원 행을 잠근 채 프로그램을 기다림. 비공개가 회원 행을 기다리면 교착이 됨 (009 research R1)
    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void 회원_행이_잠겨_있어도_비공개는_기다리지_않는다() throws Exception {
        try (Connection other = dataSource.getConnection()) {
            other.setAutoCommit(false);
            ConcurrentRequests.Sql.of("select id from member for update").run(other);
            try {
                expectNull(hide(staff, program, "사유"));
            } finally {
                other.rollback();
            }
        }
        assertThat(kindsOf(EMAIL)).containsExactly("PROGRAM_HIDDEN");
    }

    @RepeatedTest(3)
    void 비공개와_정지를_동시에_해도_둘_다_알린다() throws Exception {
        long hostId = memberId(EMAIL);
        Staff other = staff(Role.OPERATIONS);

        List<HttpResponse<String>> results = ConcurrentRequests.together(List.of(
                () -> hide(staff, program, "사유"), () -> suspend(other, hostId, "사유")));

        results.forEach(this::expectNull);
        assertThat(kindsOf(EMAIL)).containsExactlyInAnyOrder("PROGRAM_HIDDEN", "HOST_SUSPENDED");
    }

    private void expectOnly(String kind, String message, String detail) {
        List<Saved> saved = notificationsOf(EMAIL);
        assertThat(saved).hasSize(1);
        assertThat(saved.getFirst()).isEqualTo(new Saved(saved.getFirst().id(), "HOST", kind, message, detail,
                "/host/programs/" + program, "WAITING"));
    }
}
