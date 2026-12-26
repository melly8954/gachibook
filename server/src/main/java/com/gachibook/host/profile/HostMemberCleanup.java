package com.gachibook.host.profile;

import com.gachibook.host.review.ActivityNameRegistry;
import com.gachibook.host.review.HostReviewRepository;
import com.gachibook.host.suspension.HostSuspensionRepository;
import com.gachibook.image.ImagePurpose;
import com.gachibook.image.StoredImageRepository;
import java.time.Clock;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 회원이 탈퇴하거나 호스트를 그만두거나 개인정보를 지울 때의 호스트 데이터 처리. 회원 행을 잠근 트랜잭션에서 부른다 (005 research R4) */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class HostMemberCleanup {

    private final HostReviewRepository reviews;
    private final HostRepository hosts;
    private final ActivityNameRegistry names;
    private final HostSuspensionRepository suspensions;
    private final StoredImageRepository images;
    private final Clock clock;

    public HostMemberCleanup(HostReviewRepository reviews, HostRepository hosts, ActivityNameRegistry names,
            HostSuspensionRepository suspensions, StoredImageRepository images, Clock clock) {
        this.reviews = reviews;
        this.hosts = hosts;
        this.names = names;
        this.suspensions = suspensions;
        this.images = images;
        this.clock = clock;
    }

    /** 심사 중인 요청 취소. 탈퇴를 철회하거나 다시 입점해도 되살리지 않는다 */
    public void cancelPendingReview(long memberId) {
        reviews.findPending(memberId).ifPresent(review -> {
            reviews.delete(review);
            String kept = hosts.findByMemberId(memberId).map(host -> host.getInfo().getActivityName()).orElse(null);
            names.release(memberId, review.getInfo().getActivityName(), kept);
        });
    }

    /** 호스트 데이터 삭제. 사진은 표시만 남기고 정리 작업이 지운다 (005 data-model 7장) */
    public void deleteAll(long memberId) {
        reviews.deleteByMemberId(memberId);
        suspensions.deleteByMemberId(memberId);
        hosts.deleteByMemberId(memberId);
        images.requestDeletion(memberId, ImagePurpose.PROFILE, clock.instant());
        names.releaseAll(memberId);
    }
}
