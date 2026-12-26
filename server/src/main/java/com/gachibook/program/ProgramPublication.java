package com.gachibook.program;

import com.gachibook.common.persistence.AlreadyProcessedException;
import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.ApiError.FieldError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 프로그램의 공개와 비공개 (006 FR-005, research R1, R2) */
@Service
@Transactional
public class ProgramPublication {

    private final ProgramRepository programs;
    private final ProgramLock lock;
    private final ProgramQuery query;
    private final Clock clock;

    public ProgramPublication(ProgramRepository programs, ProgramLock lock, ProgramQuery query, Clock clock) {
        this.programs = programs;
        this.lock = lock;
        this.query = query;
        this.clock = clock;
    }

    /** 저장한 내용의 공개. 빠진 항목은 한 번에 모두 알린다 */
    public ProgramDetail publish(long memberId, long id, long version) {
        lock.requireOwned(memberId, id);
        lock.lockActiveHost(memberId);
        Program program = lock.lockOwned(memberId, id);
        switch (program.getDisplayStatus()) {
            case OPERATOR_HIDDEN -> throw new BusinessException(ErrorCode.PROGRAM_OPERATOR_HIDDEN, null,
                    Map.of("reason", program.getOperatorHiddenReason()));
            case PUBLIC -> throw new AlreadyProcessedException(ProgramDisplayStatus.PUBLIC);
            case DRAFT, PRIVATE -> { }
        }
        VersionCheck.requireSame(program, version);
        List<FieldError> missing = ProgramRequirements.missing(program.getContent(), program.getPlace(),
                program.getImageIds());
        if (!missing.isEmpty()) {
            throw BusinessException.invalidFields(missing);
        }
        program.publish(clock.instant());
        programs.flush();
        return query.toDetail(program);
    }

    /** 비공개로 바꾸기. 내용과 관계없이 바로 내릴 수 있게 버전을 받지 않는다 */
    public ProgramDetail unpublish(long memberId, long id) {
        Program program = lock.lockOwned(memberId, id);
        if (program.getDisplayStatus() != ProgramDisplayStatus.PUBLIC) {
            throw new AlreadyProcessedException(program.getDisplayStatus());
        }
        program.unpublish();
        programs.flush();
        return query.toDetail(program);
    }
}
