package com.gachibook.host.profile;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.member.account.Member;
import com.gachibook.member.account.MemberRepository;
import java.time.Clock;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 호스트의 상태나 활동명이 걸린 처리의 잠금 (005 research R5)
 *
 * <p>회원 행을 먼저 잠그고 나머지를 그 뒤에 읽는다. 심사, 정지, 탈퇴가 한 회원을 두고 차례로 처리된다.
 * 읽고 바꾸는 순서는 {@code member → host_review → host → host_name}이다.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class HostLock {

    private final MemberRepository members;
    private final Clock clock;

    public HostLock(MemberRepository members, Clock clock) {
        this.members = members;
        this.clock = clock;
    }

    /** 회원이 부르는 처리의 잠금. 기다리는 동안 탈퇴했으면 로그인하지 않은 것으로 본다 */
    public void lockActive(long memberId) {
        members.findForUpdate(memberId).filter(Member::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
    }

    /** 운영자가 부르는 처리의 잠금. 탈퇴 유예 중인 회원도 처리할 수 있다 */
    public void lockExisting(long memberId) {
        // 기다리는 동안 7일이 지났을 수 있어 잠근 뒤의 시각으로 판단
        members.findForUpdate(memberId).filter(member -> member.exists(clock.instant()))
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }
}
