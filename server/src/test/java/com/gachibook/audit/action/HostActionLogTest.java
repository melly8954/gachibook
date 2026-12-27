package com.gachibook.audit.action;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.AuditLogs;
import com.gachibook.support.AuditLogs.ActionLog;
import com.gachibook.support.ProgramApiTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 심사, 활동 정지, 프로그램 비공개의 작업 기록 (012 FR-001, research R5, R6) */
class HostActionLogTest extends ProgramApiTestBase {

    private AuditLogs logs;
    private Staff staff;

    @BeforeEach
    void operator() {
        logs = new AuditLogs(jdbc);
        staff = staff(Role.OPERATIONS);
    }

    @Test
    void 첫_입점의_승인을_남기고_신청_내용은_남기지_않는다() throws Exception {
        long review = applied(loggedIn(EMAIL), "흙과손");

        expectNull(approve(staff, review, version(review)));

        ActionLog log = logs.onlyActionOf(staff.id());
        expectHost(log, "HOST_APPLICATION_APPROVED", null, "심사 상태: 심사 중 → 승인");
        assertThat(log.operatorName()).isEqualTo("김운영");
        assertThat(log.operatorEmail()).isEqualTo(operators.findById(staff.id()).orElseThrow().getEmail());
        assertThat(log.clientAddress()).isIn("127.0.0.1", "0:0:0:0:0:0:0:1");
        assertThat(log.createdAt()).isEqualTo(time.instant());
        assertThat(jdbc.sql("select a::text from audit_log a where id = ?").param(log.id()).query(String.class)
                .single()).doesNotContain("흙과손", "021234567", "02-123-4567", "1234567890", "123-45-67890", "김가치",
                EMAIL);
    }

    @Test
    void 그만둔_뒤_다시_입점하는_승인도_남긴다() throws Exception {
        App host = approvedHost(EMAIL, "흙과손");
        expectNull(resign(host));
        long review = applied(host, "새이름");

        expectNull(approve(staff, review, version(review)));

        expectHost(logs.onlyActionOf(staff.id()), "HOST_APPLICATION_APPROVED", null, "심사 상태: 심사 중 → 승인");
    }

    @Test
    void 입점_반려는_사유와_함께_남긴다() throws Exception {
        long review = applied(loggedIn(EMAIL), "흙과손");

        expectNull(reject(staff, review, version(review), "소개가 부족합니다."));

        expectHost(logs.onlyActionOf(staff.id()), "HOST_APPLICATION_REJECTED", "소개가 부족합니다.",
                "심사 상태: 심사 중 → 반려");
    }

    @Test
    void 활동명_변경은_바뀐_이름을_남긴다() throws Exception {
        App host = host();
        long approved = nameRequested(host, "물레방");
        expectNull(approve(staff, approved, version(approved)));

        expectHost(logs.onlyActionOf(staff.id()), "HOST_NAME_CHANGE_APPROVED", null,
                "심사 상태: 심사 중 → 승인", "활동명: 흙과손 → 물레방");

        long rejected = nameRequested(host, "다른이름");
        expectNull(reject(staff, rejected, version(rejected), "쓸 수 없는 이름입니다."));

        // 활동명은 바뀌지 않았음
        expectHost(logs.lastActionOf(staff.id()), "HOST_NAME_CHANGE_REJECTED", "쓸 수 없는 이름입니다.",
                "심사 상태: 심사 중 → 반려");
    }

    @Test
    void 활동_정지는_함께_비공개된_프로그램의_제목을_남긴다() throws Exception {
        App host = host();
        published(host, with(fullForm(), "title", "물레 체험"));
        published(host, with(fullForm(), "title", "접시 만들기"));
        created(host, with(fullForm(), "title", "작성 중인 것"));

        expectNull(suspend(staff, memberId(EMAIL), "문의에 답하지 않음"));

        expectHost(logs.onlyActionOf(staff.id()), "HOST_SUSPENDED", "문의에 답하지 않음",
                "상태: 활동 중 → 활동 정지", "비공개된 프로그램: - → 물레 체험, 접시 만들기");

        expectNull(release(staff, memberId(EMAIL)));

        expectHost(logs.lastActionOf(staff.id()), "HOST_RELEASED", null, "상태: 활동 정지 → 활동 중");
    }

    @Test
    void 공개한_프로그램이_없으면_정지는_상태만_남긴다() throws Exception {
        host();

        expectNull(suspend(staff, memberId(EMAIL), "사유"));

        assertThat(logs.onlyActionOf(staff.id()).changes()).containsExactly("상태: 활동 중 → 활동 정지");
    }

    @Test
    void 프로그램_비공개와_해제는_그_호스트의_번호와_함께_남긴다() throws Exception {
        App host = host();
        long id = published(host, with(fullForm(), "title", "물레 체험"));

        expectNull(hide(staff, id, " 사진이 규정에 맞지 않음 "));
        expectNull(releaseHiding(staff, id));

        assertThat(logs.actionsOf(staff.id())).hasSize(2);
        ActionLog hidden = logs.actionsOf(staff.id()).getFirst();
        expectProgram(hidden, id, "PROGRAM_HIDDEN", "사진이 규정에 맞지 않음", "상태: 공개 → 운영자 비공개");
        expectProgram(logs.lastActionOf(staff.id()), id, "PROGRAM_HIDING_RELEASED", null,
                "상태: 운영자 비공개 → 비공개");
    }

    @Test
    void 거절된_처리는_남기지_않는다() throws Exception {
        App host = loggedIn(EMAIL);
        long review = applied(host, "흙과손");
        expectError(approve(staff, review, version(review) + 1), 409, "CONFLICT_MODIFIED");
        expectError(reject(staff, review, version(review), " "), 400, "VALIDATION_FAILED");
        approved(review);
        expectError(approve(staff, review, version(review)), 409, "ALREADY_PROCESSED");
        expectError(release(staff, memberId(EMAIL)), 409, "ALREADY_PROCESSED");
        expectError(suspend(staff, 0, "사유"), 404, "NOT_FOUND");
        long draft = created(host, titleOnly());
        expectError(hide(staff, draft, "사유"), 409, "ALREADY_PROCESSED");
        expectError(releaseHiding(staff, draft), 409, "ALREADY_PROCESSED");

        assertThat(logs.actionsOf(staff.id())).isEmpty();
    }

    private void expectHost(ActionLog log, String action, String reason, String... changes) {
        assertThat(log.action()).isEqualTo(action);
        assertThat(log.targetType()).isEqualTo("HOST");
        assertThat(log.targetId()).isEqualTo(memberId(EMAIL));
        assertThat(log.targetName()).isNull();
        assertThat(log.memberId()).isEqualTo(memberId(EMAIL));
        assertThat(log.reason()).isEqualTo(reason);
        assertThat(log.changes()).containsExactly(changes);
    }

    private void expectProgram(ActionLog log, long id, String action, String reason, String change) {
        assertThat(log.action()).isEqualTo(action);
        assertThat(log.targetType()).isEqualTo("PROGRAM");
        assertThat(log.targetId()).isEqualTo(id);
        assertThat(log.targetName()).isEqualTo("물레 체험");
        assertThat(log.memberId()).isEqualTo(memberId(EMAIL));
        assertThat(log.reason()).isEqualTo(reason);
        assertThat(log.changes()).containsExactly(change);
    }
}
