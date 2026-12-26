package com.gachibook.program.schedule;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProgramScheduleRepository extends JpaRepository<ProgramSchedule, Long> {

    /** 취소하거나 끝난 것을 포함해 일정이 하나라도 있는지 여부 */
    boolean existsByProgramId(long programId);

    Optional<ProgramSchedule> findByIdAndProgramId(long id, long programId);

    /** 취소되지 않았고 마지막 회차가 시작되지 않은 일정 */
    @Query("""
            select s from ProgramSchedule s join fetch s.sessions
             where s.programId = :programId and s.cancelledAt is null and s.lastStartAt > :now""")
    List<ProgramSchedule> findUnfinished(long programId, Instant now);

    /** 회차까지 한 번에 읽기 */
    @Query("select s from ProgramSchedule s join fetch s.sessions where s.id in :ids")
    List<ProgramSchedule> findWithSessions(Collection<Long> ids);
}
