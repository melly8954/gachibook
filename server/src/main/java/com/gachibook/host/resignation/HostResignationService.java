package com.gachibook.host.resignation;

import com.gachibook.booking.core.BookingPresence;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.Host;
import com.gachibook.host.profile.HostLock;
import com.gachibook.host.profile.HostMemberCleanup;
import com.gachibook.host.profile.HostRepository;
import com.gachibook.host.profile.HostStatus;
import com.gachibook.program.ProgramHostEvents;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 호스트 그만두기 (005 FR-008, research R8) */
@Service
@Transactional
public class HostResignationService {

    private final HostRepository hosts;
    private final HostMemberCleanup cleanup;
    private final ProgramHostEvents programs;
    private final BookingPresence bookings;
    private final HostLock lock;

    public HostResignationService(HostRepository hosts, HostMemberCleanup cleanup, ProgramHostEvents programs,
            BookingPresence bookings, HostLock lock) {
        this.hosts = hosts;
        this.cleanup = cleanup;
        this.programs = programs;
        this.bookings = bookings;
        this.lock = lock;
    }

    /** 그만둘 수 없는 이유 전체. 비어 있으면 그만둘 수 있다 */
    @Transactional(readOnly = true)
    public List<ResignBlockReason> findBlockReasons(long memberId) {
        return blockReasons(requireWorking(hosts.findByMemberId(memberId)));
    }

    /** 그만두기. 화면이 확인한 뒤에 바뀌었을 수 있어 잠근 뒤 다시 확인한다 */
    public void resign(long memberId) {
        lock.lockActive(memberId);
        Host host = requireWorking(hosts.findForUpdate(memberId));
        List<ResignBlockReason> reasons = blockReasons(host);
        if (!reasons.isEmpty()) {
            throw new BusinessException(ErrorCode.HOST_RESIGN_BLOCKED, null, Map.of("reasons", reasons));
        }
        // 호스트 센터에 들어갈 수 없어 활동명 변경의 결과를 볼 곳이 없음
        cleanup.cancelPendingReview(memberId);
        host.resign();
    }

    private List<ResignBlockReason> blockReasons(Host host) {
        List<ResignBlockReason> reasons = new ArrayList<>();
        if (host.getStatus() == HostStatus.SUSPENDED) {
            reasons.add(ResignBlockReason.SUSPENDED);
        }
        if (programs.hasPublic(host.getMemberId())) {
            reasons.add(ResignBlockReason.PUBLIC_PROGRAM);
        }
        if (bookings.hasActiveAsHost(host.getMemberId())) {
            reasons.add(ResignBlockReason.HOST_ACTIVE_BOOKING);
        }
        return reasons;
    }

    private static Host requireWorking(Optional<Host> host) {
        return host.filter(Host::isWorking).orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN));
    }
}
