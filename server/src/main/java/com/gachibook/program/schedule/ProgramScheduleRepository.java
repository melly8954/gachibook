package com.gachibook.program.schedule;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProgramScheduleRepository extends JpaRepository<ProgramSchedule, Long> {

    /** 취소하거나 끝난 것을 포함해 일정이 하나라도 있는지 여부 */
    boolean existsByProgramId(long programId);
}
