package com.gachibook.program;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.Host;
import com.gachibook.host.profile.HostRepository;
import com.gachibook.host.profile.HostStatus;
import com.gachibook.member.account.Member;
import com.gachibook.member.account.MemberRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 프로그램을 바꾸는 처리의 잠금과 확인 (006 research R3, R11)
 *
 * <p>잠그는 순서는 {@code member → category → program → program_schedule → stored_image}이고, 지금 시각은 잠근 뒤에 구한다.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ProgramLock {

    private final MemberRepository members;
    private final HostRepository hosts;
    private final ProgramRepository programs;

    public ProgramLock(MemberRepository members, HostRepository hosts, ProgramRepository programs) {
        this.members = members;
        this.hosts = hosts;
        this.programs = programs;
    }

    /** 활동 중인 호스트만 하는 처리의 잠금 (005 FR-003). 정지, 그만두기, 탈퇴가 이 처리와 엇갈리지 않는다 */
    public void lockActiveHost(long memberId) {
        // 기다리는 동안 탈퇴했으면 로그인하지 않은 것으로 봄
        members.findForShare(memberId).filter(Member::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
        requireActiveHost(memberId);
    }

    /** 잠그지 않는 확인. 외부를 부르기 전에 거절할 요청을 거른다 */
    void requireActiveHost(long memberId) {
        HostStatus status = hosts.findByMemberId(memberId).map(Host::getStatus).orElse(HostStatus.RESIGNED);
        switch (status) {
            case ACTIVE -> { }
            case SUSPENDED -> throw new BusinessException(ErrorCode.HOST_SUSPENDED);
            case RESIGNED -> throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    /** 자기 프로그램을 잠그고 조회. 남의 것과 삭제 표시된 것은 없는 것과 같다 (001 FR-016) */
    public Program lockOwned(long memberId, long id) {
        return programs.findOwnedForUpdate(id, memberId).orElseThrow(ProgramLock::notFound);
    }

    /** 잠그지 않는 조회. 같은 트랜잭션에서 이어 잠그면 옛 값이 보이므로 읽기만 할 때 쓴다 */
    public Program findOwned(long memberId, long id) {
        return programs.findOwned(id, memberId).orElseThrow(ProgramLock::notFound);
    }

    /** 호스트 상태보다 먼저 답해야 하는 404의 확인 */
    public void requireOwned(long memberId, long id) {
        if (!programs.existsByIdAndHostMemberIdAndDeletedAtIsNull(id, memberId)) {
            throw notFound();
        }
    }

    private static BusinessException notFound() {
        return new BusinessException(ErrorCode.NOT_FOUND);
    }
}
