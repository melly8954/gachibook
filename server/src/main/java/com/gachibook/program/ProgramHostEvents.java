package com.gachibook.program;

import com.gachibook.audit.purge.PurgedItem;
import com.gachibook.booking.core.BookingPresence;
import com.gachibook.image.ImagePurpose;
import com.gachibook.image.StoredImageRepository;
import com.gachibook.program.schedule.ProgramScheduleRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 호스트를 정지하거나, 호스트를 그만두거나, 회원이 탈퇴하거나, 개인정보를 지울 때의 프로그램 처리 (006 research R3, R9)
 *
 * <p>회원 행을 배타 잠금한 트랜잭션에서 부른다. 공개는 회원 행을 공유 잠금하므로 확인한 뒤에 새로 공개되지 않는다.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ProgramHostEvents {

    private final ProgramRepository programs;
    private final ProgramScheduleRepository schedules;
    private final StoredImageRepository images;
    private final BookingPresence bookings;
    private final Clock clock;

    public ProgramHostEvents(ProgramRepository programs, ProgramScheduleRepository schedules,
            StoredImageRepository images, BookingPresence bookings, Clock clock) {
        this.programs = programs;
        this.schedules = schedules;
        this.images = images;
        this.bookings = bookings;
        this.clock = clock;
    }

    /** 공개한 프로그램이 있는지 여부. 있으면 탈퇴와 그만두기를 거절한다 (004 FR-004, 005 FR-008) */
    public boolean hasPublic(long memberId) {
        return programs.existsByHostMemberIdAndStatus(memberId, ProgramStatus.PUBLIC);
    }

    /**
     * 공개한 프로그램을 모두 비공개로 바꾸기. 정지를 해제해도 되돌리지 않는다 (005 FR-003)
     *
     * @return 비공개로 바꾼 프로그램의 제목. 정지의 작업 기록에 적는다 (012 research R6)
     */
    public List<String> unpublishAll(long memberId) {
        List<Program> published = programs.findPublicForUpdate(memberId);
        published.forEach(Program::unpublish);
        return published.stream().map(program -> program.getContent().getTitle()).toList();
    }

    /**
     * 프로그램 데이터 삭제. 사진은 표시만 남기고 정리 작업이 지운다 (006 data-model 5장)
     *
     * <p>예약을 받은 적이 있는 프로그램은 손님의 지난 예약에 필요한 것만 남긴다(006 research R9).
     *
     * @return 실제로 지운 항목. 파기 기록에 적는다 (012 FR-004)
     */
    public Set<PurgedItem> deleteAll(long memberId) {
        // 일정을 바꾸는 처리와 엇갈리지 않게 프로그램부터 잠금 (006 research R11)
        List<Long> ids = programs.findIdsForUpdate(memberId);
        Instant now = clock.instant();
        if (!ids.isEmpty()) {
            schedules.lockByProgramIds(ids);
            Set<Long> booked = bookings.findBookedPrograms(memberId);
            delete(ids.stream().filter(id -> !booked.contains(id)).toList());
            keepRecords(booked, now);
        }
        int photos = images.requestDeletion(memberId, ImagePurpose.PROGRAM, now);
        return ids.isEmpty() && photos == 0 ? Set.of() : Set.of(PurgedItem.PROGRAMS);
    }

    private void delete(List<Long> ids) {
        if (!ids.isEmpty()) {
            schedules.deleteByProgramIds(ids);
            programs.deleteByIds(ids);
        }
    }

    private void keepRecords(Set<Long> ids, Instant now) {
        if (!ids.isEmpty()) {
            programs.findAllById(ids).forEach(program -> program.keepRecordOnly(now));
            schedules.eraseCancelReasons(ids, now);
        }
    }
}
