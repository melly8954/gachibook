package com.gachibook.program.schedule;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProgramScheduleRepository extends JpaRepository<ProgramSchedule, Long> {

    /** 취소하거나 끝난 것을 포함해 일정이 하나라도 있는지 여부 */
    boolean existsByProgramId(long programId);

    Optional<ProgramSchedule> findByIdAndProgramId(long id, long programId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ProgramSchedule s where s.id = :id")
    Optional<ProgramSchedule> findForUpdate(long id);

    /** 엔티티로 읽으면 이어서 잠근 뒤에도 옛 값이 보이므로 값만 읽는다 */
    @Query("select s.programId from ProgramSchedule s where s.id = :id")
    Optional<Long> findProgramId(long id);

    /** 취소되지 않았고 마지막 회차가 시작되지 않은 일정 */
    @Query("""
            select s from ProgramSchedule s join fetch s.sessions
             where s.programId = :programId and s.cancelledAt is null and s.lastStartAt > :now""")
    List<ProgramSchedule> findUnfinished(long programId, Instant now);

    /** 회차까지 한 번에 읽기 */
    @Query("select s from ProgramSchedule s join fetch s.sessions where s.id in :ids")
    List<ProgramSchedule> findWithSessions(Collection<Long> ids);

    /** 번호 순서로 잠금 */
    @Query(value = "select id from program_schedule where program_id in (:programIds) order by id for update",
            nativeQuery = true)
    List<Long> lockByProgramIds(Collection<Long> programIds);

    /** 프로그램의 모든 일정 삭제. 회차는 DB가 함께 지운다 */
    @Modifying
    @Query(value = "delete from program_schedule where program_id in (:programIds)", nativeQuery = true)
    void deleteByProgramIds(Collection<Long> programIds);

    @Modifying
    @Query("""
            update ProgramSchedule s set s.cancelReason = null, s.version = s.version + 1, s.updatedAt = :now
             where s.programId in :programIds and s.cancelReason is not null""")
    void eraseCancelReasons(Collection<Long> programIds, Instant now);
}
