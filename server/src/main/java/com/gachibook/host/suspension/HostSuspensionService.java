package com.gachibook.host.suspension;

import com.gachibook.common.persistence.AlreadyProcessedException;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.Host;
import com.gachibook.host.profile.HostLock;
import com.gachibook.host.profile.HostRepository;
import com.gachibook.host.profile.HostStatus;
import com.gachibook.notification.core.NotificationMessage;
import com.gachibook.notification.core.NotificationRecorder;
import com.gachibook.program.ProgramHostEvents;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자의 활동 정지와 해제 (005 FR-003, research R5)
 *
 * <p>탈퇴 유예 중인 호스트도 처리한다. 호스트가 그사이 프로필을 고쳤다고 막히지 않게 버전은 받지 않는다.
 * 012의 작업 기록을 같은 트랜잭션에 더할 수 있게 처리마다 메서드 하나로 끝낸다(host-api 5장).
 */
@Service
@Transactional
public class HostSuspensionService {

    private final HostRepository hosts;
    private final HostSuspensionRepository suspensions;
    private final ProgramHostEvents programs;
    private final HostLock lock;
    private final NotificationRecorder notifications;

    public HostSuspensionService(HostRepository hosts, HostSuspensionRepository suspensions,
            ProgramHostEvents programs, HostLock lock, NotificationRecorder notifications) {
        this.hosts = hosts;
        this.suspensions = suspensions;
        this.programs = programs;
        this.lock = lock;
        this.notifications = notifications;
    }

    /** 활동 정지. 공개한 프로그램은 모두 비공개로 바뀐다 */
    public void suspend(long memberId, String reason, long operatorId) {
        lockHost(memberId, HostStatus.ACTIVE).suspend();
        suspensions.save(HostSuspension.suspended(memberId, reason, operatorId));
        programs.unpublishAll(memberId);
        notifications.record(memberId, NotificationMessage.hostSuspended(reason));
    }

    /** 정지 해제 */
    public void release(long memberId, long operatorId) {
        lockHost(memberId, HostStatus.SUSPENDED).release();
        suspensions.save(HostSuspension.released(memberId, operatorId));
        notifications.record(memberId, NotificationMessage.hostReleased());
    }

    private Host lockHost(long memberId, HostStatus required) {
        lock.lockExisting(memberId);
        Host host = hosts.findForUpdate(memberId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (host.getStatus() != required) {
            throw new AlreadyProcessedException(host.getStatus());
        }
        return host;
    }
}
