package com.gachibook.host.review;

import com.gachibook.common.persistence.MutableEntity;
import com.gachibook.host.profile.ActivityName;
import com.gachibook.host.profile.HostInfo;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import org.hibernate.annotations.DynamicUpdate;

/** 심사 요청 (005 data-model 3장). 활동명 변경이면 호스트 정보에 활동명만 있다 */
@Entity
@DynamicUpdate
public class HostReview extends MutableEntity {

    static final int REASON_MAX_LENGTH = 500;

    @Column(nullable = false, updatable = false)
    private long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 12)
    private ReviewType type;

    @Embedded
    private HostInfo info;

    @Column(length = ActivityName.MAX_LENGTH)
    private String previousActivityName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ReviewStatus status;

    @Column(nullable = false)
    private Instant requestedAt;

    @Column(length = REASON_MAX_LENGTH)
    private String rejectReason;

    private Long reviewedBy;

    private Instant reviewedAt;

    protected HostReview() {
    }

    /**
     * 입점 신청
     *
     * @param previousActivityName 그만둔 호스트의 활동명. 처음 입점이면 null
     */
    static HostReview onboarding(long memberId, HostInfo info, String previousActivityName, Instant now) {
        HostReview review = new HostReview();
        review.memberId = memberId;
        review.type = ReviewType.ONBOARDING;
        review.info = info;
        review.previousActivityName = previousActivityName;
        review.status = ReviewStatus.PENDING;
        review.requestedAt = now;
        return review;
    }

    /** 활동명 변경 요청 */
    static HostReview nameChange(long memberId, HostInfo nameOnly, String currentName, Instant now) {
        HostReview review = onboarding(memberId, nameOnly, currentName, now);
        review.type = ReviewType.NAME_CHANGE;
        return review;
    }

    /** 심사 중인 활동명 변경을 새 이름으로 다시 요청. 심사 순서도 뒤로 간다 (005 research R4) */
    void requestAgain(HostInfo nameOnly, Instant now) {
        this.info = nameOnly;
        this.requestedAt = now;
    }

    void approve(long operatorId, Instant now) {
        finish(ReviewStatus.APPROVED, operatorId, now);
    }

    void reject(String reason, long operatorId, Instant now) {
        finish(ReviewStatus.REJECTED, operatorId, now);
        this.rejectReason = reason.strip();
    }

    private void finish(ReviewStatus result, long operatorId, Instant now) {
        this.status = result;
        this.reviewedBy = operatorId;
        this.reviewedAt = now;
    }

    public long getMemberId() {
        return memberId;
    }

    public ReviewType getType() {
        return type;
    }

    public HostInfo getInfo() {
        return info;
    }

    public String getPreviousActivityName() {
        return previousActivityName;
    }

    public ReviewStatus getStatus() {
        return status;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public String getRejectReason() {
        return rejectReason;
    }
}
