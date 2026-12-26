package com.gachibook.program;

import com.gachibook.image.ImagePurpose;
import com.gachibook.image.StoredImageRepository;
import com.gachibook.program.schedule.ProgramScheduleRepository;
import java.time.Clock;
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
    private final Clock clock;

    public ProgramHostEvents(ProgramRepository programs, ProgramScheduleRepository schedules,
            StoredImageRepository images, Clock clock) {
        this.programs = programs;
        this.schedules = schedules;
        this.images = images;
        this.clock = clock;
    }

    /** 공개한 프로그램이 있는지 여부. 있으면 탈퇴와 그만두기를 거절한다 (004 FR-004, 005 FR-008) */
    public boolean hasPublic(long memberId) {
        return programs.existsByHostMemberIdAndStatus(memberId, ProgramStatus.PUBLIC);
    }

    /** 공개한 프로그램을 모두 비공개로 바꾸기. 정지를 해제해도 되돌리지 않는다 (005 FR-003) */
    public void unpublishAll(long memberId) {
        programs.findPublicForUpdate(memberId).forEach(Program::unpublish);
    }

    /** 프로그램 데이터 삭제. 사진은 표시만 남기고 정리 작업이 지운다 (006 data-model 5장) */
    public void deleteAll(long memberId) {
        // 일정을 바꾸는 처리와 엇갈리지 않게 프로그램부터 잠금 (006 research R11)
        programs.findIdsForUpdate(memberId);
        schedules.deleteByHostMemberId(memberId);
        programs.deleteByHostMemberId(memberId);
        images.requestDeletion(memberId, ImagePurpose.PROGRAM, clock.instant());
    }
}
