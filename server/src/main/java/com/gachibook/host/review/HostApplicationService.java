package com.gachibook.host.review;

import com.gachibook.common.persistence.AlreadyProcessedException;
import com.gachibook.host.profile.Host;
import com.gachibook.host.profile.HostInfo;
import com.gachibook.host.profile.HostInfoView;
import com.gachibook.host.profile.HostLock;
import com.gachibook.host.profile.HostRepository;
import com.gachibook.host.profile.HostStatus;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회원의 입점 신청과 상태 조회 (005 FR-001, FR-004) */
@Service
@Transactional
public class HostApplicationService {

    private final HostReviewRepository reviews;
    private final HostRepository hosts;
    private final ActivityNameRegistry names;
    private final HostLock lock;
    private final Clock clock;

    public HostApplicationService(HostReviewRepository reviews, HostRepository hosts, ActivityNameRegistry names,
            HostLock lock, Clock clock) {
        this.reviews = reviews;
        this.hosts = hosts;
        this.names = names;
        this.lock = lock;
        this.clock = clock;
    }

    /** 입점 상태 조회 */
    @Transactional(readOnly = true)
    public HostApplicationView get(long memberId) {
        return read(memberId).toView();
    }

    /** 입점 신청 */
    public HostApplicationView apply(long memberId, HostInfo info) {
        lock.lockActive(memberId);
        Current current = read(memberId);
        if (!current.state().canApply()) {
            throw new AlreadyProcessedException(current.state());
        }
        names.register(memberId, info.getActivityName());
        String previousName = current.host().map(host -> host.getInfo().getActivityName()).orElse(null);
        HostReview review = reviews.save(HostReview.onboarding(memberId, info, previousName, clock.instant()));
        return new Current(Optional.of(review), current.host()).toView();
    }

    // 승인과 겹쳐도 신청하기 전으로 보이지 않게 심사를 호스트보다 먼저 읽음
    private Current read(long memberId) {
        Optional<HostReview> last = reviews.findFirstByMemberIdAndTypeOrderByIdDesc(memberId, ReviewType.ONBOARDING);
        return new Current(last, hosts.findByMemberId(memberId));
    }

    /** 입점 상태를 정하는 값. 상태는 저장하지 않고 여기서 계산한다 (005 research R2) */
    private record Current(Optional<HostReview> last, Optional<Host> host) {

        HostApplicationState state() {
            HostStatus hostStatus = host.map(Host::getStatus).orElse(null);
            if (hostStatus == HostStatus.ACTIVE) {
                return HostApplicationState.APPROVED;
            }
            if (hostStatus == HostStatus.SUSPENDED) {
                return HostApplicationState.SUSPENDED;
            }
            ReviewStatus review = last.map(HostReview::getStatus).orElse(null);
            if (review == ReviewStatus.PENDING) {
                return HostApplicationState.PENDING;
            }
            if (review == ReviewStatus.REJECTED) {
                return HostApplicationState.REJECTED;
            }
            return hostStatus == HostStatus.RESIGNED ? HostApplicationState.RESIGNED : HostApplicationState.NONE;
        }

        HostApplicationView toView() {
            HostApplicationState state = state();
            return switch (state) {
                case PENDING, REJECTED -> {
                    HostReview review = last.orElseThrow();
                    yield new HostApplicationView(state, HostInfoView.from(review.getInfo()),
                            review.getRequestedAt(), review.getRejectReason());
                }
                case RESIGNED -> new HostApplicationView(state,
                        HostInfoView.from(host.orElseThrow().getInfo()), null, null);
                case NONE, APPROVED, SUSPENDED -> new HostApplicationView(state, null, null, null);
            };
        }
    }
}
