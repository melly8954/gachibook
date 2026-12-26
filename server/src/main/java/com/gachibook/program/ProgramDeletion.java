package com.gachibook.program;

import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.program.schedule.ProgramScheduleRepository;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 프로그램의 삭제 (006 FR-010, research R9) */
@Service
@Transactional
public class ProgramDeletion {

    /** 삭제할 수 없는 이유 */
    enum Blocker {
        PUBLIC, DRAFT_HAS_SCHEDULE
    }

    private final ProgramRepository programs;
    private final ProgramScheduleRepository schedules;
    private final ProgramLock lock;
    private final Clock clock;

    public ProgramDeletion(ProgramRepository programs, ProgramScheduleRepository schedules, ProgramLock lock,
            Clock clock) {
        this.programs = programs;
        this.schedules = schedules;
        this.lock = lock;
        this.clock = clock;
    }

    /** 삭제. 공개한 적이 없으면 완전히 지우고, 있으면 지난 예약이 가리킬 수 있어 삭제 표시만 한다 */
    public void delete(long memberId, long id, long version) {
        Program program = lock.lockOwned(memberId, id);
        switch (program.getStatus()) {
            case PUBLIC -> throw blocked(Blocker.PUBLIC);
            case DRAFT -> {
                if (schedules.existsByProgramId(id)) {
                    throw blocked(Blocker.DRAFT_HAS_SCHEDULE);
                }
                VersionCheck.requireSame(program, version);
                programs.delete(program);
            }
            case PRIVATE -> {
                VersionCheck.requireSame(program, version);
                program.markDeleted(clock.instant());
            }
        }
    }

    private static BusinessException blocked(Blocker reason) {
        return new BusinessException(ErrorCode.PROGRAM_DELETE_BLOCKED, null, Map.of("reasons", List.of(reason)));
    }
}
