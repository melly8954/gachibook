package com.gachibook.program.schedule;

import static com.gachibook.program.schedule.QProgramSchedule.programSchedule;

import com.gachibook.booking.core.BookingPresence;
import com.gachibook.booking.core.ScheduleBookings;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.notification.announcement.ScheduleAnnouncementRepository;
import com.gachibook.program.Program;
import com.gachibook.program.ProgramContent;
import com.gachibook.program.ProgramLock;
import com.gachibook.program.ProgramRepository;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 호스트의 일정 조회 (006 H-05, research R5) */
@Repository
@Transactional(readOnly = true)
public class ScheduleQuery {

    /** 목록의 탭. 탭마다 정렬이 정해져 있다 */
    public enum Tab {
        UPCOMING, PAST, CANCELLED
    }

    private final JPAQueryFactory queries;
    private final ProgramLock lock;
    private final ProgramRepository programs;
    private final ProgramScheduleRepository schedules;
    private final BookingPresence bookings;
    private final ScheduleAnnouncementRepository announcements;
    private final Clock clock;

    public ScheduleQuery(EntityManager entityManager, ProgramLock lock, ProgramRepository programs,
            ProgramScheduleRepository schedules, BookingPresence bookings,
            ScheduleAnnouncementRepository announcements, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.lock = lock;
        this.programs = programs;
        this.schedules = schedules;
        this.bookings = bookings;
        this.announcements = announcements;
        this.clock = clock;
    }

    /** 자기 프로그램의 일정 한 쪽 */
    public PageResponse<ScheduleDetail> find(long memberId, long programId, Tab tab, PageQuery page) {
        return find(programId, lock.findOwned(memberId, programId).getContent(), tab, page);
    }

    /** 운영자가 보는 일정 한 쪽. 호스트와 삭제 여부를 가리지 않는다 (011 A-11) */
    public PageResponse<ScheduleDetail> findForOperator(long programId, Tab tab, PageQuery page) {
        Program found = programs.findById(programId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        return find(programId, found.getContent(), tab, page);
    }

    private PageResponse<ScheduleDetail> find(long programId, ProgramContent program, Tab tab, PageQuery page) {
        Pageable pageable = page.toPageable(Set.of(), Sort.unsorted());
        Instant now = clock.instant();
        BooleanExpression where = programSchedule.programId.eq(programId).and(conditionOf(tab, now));
        List<ProgramSchedule> found = queries.selectFrom(programSchedule).where(where)
                .orderBy(orderOf(tab), programSchedule.id.asc())
                .offset(pageable.getOffset()).limit(pageable.getPageSize()).fetch();
        // 행마다 회차를 조회하지 않게 위에서 읽은 일정의 회차를 한 번에 채움
        List<Long> ids = found.stream().map(ProgramSchedule::getId).toList();
        schedules.findWithSessions(ids);
        Map<Long, ScheduleBookings> counts = bookings.countBySchedule(ids);
        Map<Long, Long> sent = announcements.countBySchedule(ids);
        Long total = queries.select(programSchedule.count()).from(programSchedule).where(where).fetchOne();
        return PageResponse.from(new PageImpl<>(
                found.stream().map(one -> ScheduleDetail.of(one, program, counts.get(one.getId()),
                        sent.getOrDefault(one.getId(), 0L), now)).toList(),
                pageable, total == null ? 0 : total));
    }

    private static BooleanExpression conditionOf(Tab tab, Instant now) {
        return switch (tab) {
            case UPCOMING -> programSchedule.cancelledAt.isNull().and(programSchedule.lastStartAt.gt(now));
            case PAST -> programSchedule.cancelledAt.isNull().and(programSchedule.lastStartAt.loe(now));
            case CANCELLED -> programSchedule.cancelledAt.isNotNull();
        };
    }

    private static OrderSpecifier<Instant> orderOf(Tab tab) {
        return switch (tab) {
            case UPCOMING -> programSchedule.firstStartAt.asc();
            case PAST -> programSchedule.lastStartAt.desc();
            case CANCELLED -> programSchedule.cancelledAt.desc();
        };
    }

    /** 자기 프로그램의 일정 하나 */
    public ScheduleDetail get(long memberId, long programId, long id) {
        ProgramContent program = lock.findOwned(memberId, programId).getContent();
        return schedules.findByIdAndProgramId(id, programId)
                .map(schedule -> ScheduleDetail.of(schedule, program, bookings.countOf(id),
                        announcements.countByScheduleId(id), clock.instant()))
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }
}
