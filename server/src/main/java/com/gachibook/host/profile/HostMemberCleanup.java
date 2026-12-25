package com.gachibook.host.profile;

import com.gachibook.host.review.ActivityNameRegistry;
import com.gachibook.host.review.HostReviewRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 회원이 탈퇴하거나 개인정보를 지울 때의 호스트 데이터 처리. 회원 행을 잠근 트랜잭션에서 부른다 (005 research R4) */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class HostMemberCleanup {

    private final HostReviewRepository reviews;
    private final HostRepository hosts;
    private final ActivityNameRegistry names;

    public HostMemberCleanup(HostReviewRepository reviews, HostRepository hosts, ActivityNameRegistry names) {
        this.reviews = reviews;
        this.hosts = hosts;
        this.names = names;
    }

    /** 심사 중인 요청 취소. 탈퇴를 철회해도 되살리지 않는다 */
    public void cancelPendingReview(long memberId) {
        reviews.findPending(memberId).ifPresent(review -> {
            reviews.delete(review);
            String kept = hosts.findByMemberId(memberId).map(host -> host.getInfo().getActivityName()).orElse(null);
            names.release(memberId, review.getInfo().getActivityName(), kept);
        });
    }

    /** 호스트 데이터 삭제 (005 data-model 7장) */
    public void deleteAll(long memberId) {
        reviews.deleteByMemberId(memberId);
        hosts.deleteByMemberId(memberId);
        names.releaseAll(memberId);
    }
}
