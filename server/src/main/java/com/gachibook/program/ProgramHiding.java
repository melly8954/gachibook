package com.gachibook.program;

import com.gachibook.audit.action.ActionRecorder;
import com.gachibook.audit.action.AuditAction;
import com.gachibook.audit.action.AuditChange;
import com.gachibook.audit.action.AuditTarget;
import com.gachibook.common.export.StatusName;
import com.gachibook.common.persistence.AlreadyProcessedException;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.notification.core.NotificationMessage;
import com.gachibook.notification.core.NotificationRecorder;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자의 프로그램 비공개와 해제 (011 FR-001, research R1)
 *
 * <p>호스트가 그사이 내용을 고쳤다고 막히지 않게 버전은 받지 않는다. 이미 들어온 예약은 바꾸지 않는다(011 research R2).
 * 알림과 작업 기록은 같은 트랜잭션에서 저장한다(009 FR-001, 012 FR-006).
 */
@Service
@Transactional
public class ProgramHiding {

    // ProgramDisplayStatus에 더하면 목록의 상태 조건으로 보낼 수 있게 되므로 따로 둠
    private enum Removed {
        DELETED
    }

    private final ProgramRepository programs;
    private final NotificationRecorder notifications;
    private final ActionRecorder audit;

    public ProgramHiding(ProgramRepository programs, NotificationRecorder notifications,
            ActionRecorder audit) {
        this.programs = programs;
        this.notifications = notifications;
        this.audit = audit;
    }

    /** 비공개. 공개나 비공개인 프로그램만 할 수 있다 */
    public void hide(long id, String reason, long operatorId) {
        Program program = lock(id);
        if (!program.isHidable()) {
            throw new AlreadyProcessedException(program.getDisplayStatus());
        }
        String stripped = reason.strip();
        ProgramDisplayStatus before = program.getDisplayStatus();
        program.hideByOperator(stripped);
        notifications.record(program.getHostMemberId(),
                NotificationMessage.programHidden(id, program.getContent().getTitle(), stripped));
        record(program, before, AuditAction.PROGRAM_HIDDEN, stripped, operatorId);
    }

    /** 비공개 해제. 비공개로 남고 다시 공개하는 것은 호스트다 */
    public void release(long id, long operatorId) {
        Program program = lock(id);
        if (!program.isHidingReleasable()) {
            throw new AlreadyProcessedException(program.getDisplayStatus());
        }
        ProgramDisplayStatus before = program.getDisplayStatus();
        program.releaseHiding();
        notifications.record(program.getHostMemberId(),
                NotificationMessage.programHidingReleased(id, program.getContent().getTitle()));
        record(program, before, AuditAction.PROGRAM_HIDING_RELEASED, null, operatorId);
    }

    private void record(Program program, ProgramDisplayStatus before, AuditAction action, String reason,
            long operatorId) {
        audit.record(operatorId, action, AuditTarget.program(program.getId(), program.getContent().getTitle(),
                program.getHostMemberId()), reason, List.of(new AuditChange("상태", StatusName.ofProgram(before),
                StatusName.ofProgram(program.getDisplayStatus()))));
    }

    // 신청은 같은 행을 공유 잠금하고 공개와 정지는 배타 잠금하므로 이 행만 잠그면 엇갈리지 않음 (008 research R2)
    private Program lock(long id) {
        Program program = programs.findForUpdate(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (program.isDeleted()) {
            throw new AlreadyProcessedException(Removed.DELETED);
        }
        return program;
    }
}
