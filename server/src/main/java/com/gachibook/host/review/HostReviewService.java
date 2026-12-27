package com.gachibook.host.review;

import com.gachibook.audit.action.ActionRecorder;
import com.gachibook.audit.action.AuditAction;
import com.gachibook.audit.action.AuditChanges;
import com.gachibook.audit.action.AuditTarget;
import com.gachibook.audit.action.AuditValues;
import com.gachibook.common.export.StatusName;
import com.gachibook.common.persistence.AlreadyProcessedException;
import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.Host;
import com.gachibook.host.profile.HostLock;
import com.gachibook.host.profile.HostRepository;
import com.gachibook.notification.core.NotificationMessage;
import com.gachibook.notification.core.NotificationRecorder;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자의 심사 처리 (005 FR-002, research R4)
 *
 * <p>작업 기록은 같은 트랜잭션에서 남긴다(012 FR-006).
 */
@Service
@Transactional
public class HostReviewService {

    private static final String STATUS = "심사 상태";

    private final HostReviewRepository reviews;
    private final HostRepository hosts;
    private final ActivityNameRegistry names;
    private final HostLock lock;
    private final NotificationRecorder notifications;
    private final ActionRecorder audit;
    private final Clock clock;

    public HostReviewService(HostReviewRepository reviews, HostRepository hosts, ActivityNameRegistry names,
            HostLock lock, NotificationRecorder notifications, ActionRecorder audit, Clock clock) {
        this.reviews = reviews;
        this.hosts = hosts;
        this.names = names;
        this.lock = lock;
        this.notifications = notifications;
        this.audit = audit;
        this.clock = clock;
    }

    /** 승인. 입점이면 신청한 내용으로 호스트를 만들거나 되돌리고, 활동명 변경이면 이름만 바꾼다. 더 쓰지 않는 이전 활동명은 푼다 */
    public void approve(long id, long version, long operatorId) {
        HostReview review = lockPending(id, version);
        Instant now = clock.instant();
        review.approve(operatorId, now);
        notifications.record(review.getMemberId(), review.getType() == ReviewType.NAME_CHANGE
                ? NotificationMessage.nameChangeApproved() : NotificationMessage.hostApplicationApproved());
        Optional<Host> existing = hosts.findForUpdate(review.getMemberId());
        recordApproval(review, existing, operatorId);
        if (existing.isEmpty()) {
            hosts.save(new Host(review.getMemberId(), review.getInfo(), now));
            return;
        }
        Host host = existing.get();
        String previousName = host.getInfo().getActivityName();
        if (review.getType() == ReviewType.NAME_CHANGE) {
            host.rename(review.getInfo().getActivityName());
        } else {
            host.onboard(review.getInfo(), now);
        }
        names.release(review.getMemberId(), previousName, review.getInfo().getActivityName());
    }

    /** 반려. 호스트의 지금 이름이 아니면 요청한 활동명을 푼다 */
    public void reject(long id, long version, String reason, long operatorId) {
        HostReview review = lockPending(id, version);
        review.reject(reason, operatorId, clock.instant());
        notifications.record(review.getMemberId(), review.getType() == ReviewType.NAME_CHANGE
                ? NotificationMessage.nameChangeRejected(reason) : NotificationMessage.hostApplicationRejected(reason));
        audit.record(operatorId, review.getType() == ReviewType.NAME_CHANGE ? AuditAction.HOST_NAME_CHANGE_REJECTED
                : AuditAction.HOST_APPLICATION_REJECTED, AuditTarget.host(review.getMemberId()), reason,
                AuditChanges.between(new AuditValues().add(STATUS, StatusName.ofReview(ReviewStatus.PENDING)),
                        new AuditValues().add(STATUS, StatusName.ofReview(review.getStatus()))));
        String kept = hosts.findByMemberId(review.getMemberId()).map(host -> host.getInfo().getActivityName())
                .orElse(null);
        names.release(review.getMemberId(), review.getInfo().getActivityName(), kept);
    }

    // 012 research R5: 신청 내용에는 회원의 정보가 있어 상태만 적고, 활동명은 바뀐 때만 적음
    private void recordApproval(HostReview review, Optional<Host> host, long operatorId) {
        AuditValues before = new AuditValues().add(STATUS, StatusName.ofReview(ReviewStatus.PENDING));
        AuditValues after = new AuditValues().add(STATUS, StatusName.ofReview(review.getStatus()));
        if (review.getType() == ReviewType.NAME_CHANGE) {
            before.add("활동명", host.map(found -> found.getInfo().getActivityName()).orElse(null));
            after.add("활동명", review.getInfo().getActivityName());
        }
        audit.record(operatorId, review.getType() == ReviewType.NAME_CHANGE ? AuditAction.HOST_NAME_CHANGE_APPROVED
                : AuditAction.HOST_APPLICATION_APPROVED, AuditTarget.host(review.getMemberId()),
                AuditChanges.between(before, after));
    }

    // 이미 처리된 심사는 버전도 다르므로 상태를 먼저 봐야 처리되었다고 알릴 수 있음
    private HostReview lockPending(long id, long version) {
        lock.lockExisting(reviews.findMemberId(id).orElseThrow(HostReviewService::notFound));
        // 기다리는 동안 탈퇴해 취소됐을 수 있음
        HostReview review = reviews.findById(id).orElseThrow(HostReviewService::notFound);
        if (review.getStatus() != ReviewStatus.PENDING) {
            throw new AlreadyProcessedException(review.getStatus());
        }
        VersionCheck.requireSame(review, version);
        return review;
    }

    private static BusinessException notFound() {
        return new BusinessException(ErrorCode.NOT_FOUND);
    }
}
