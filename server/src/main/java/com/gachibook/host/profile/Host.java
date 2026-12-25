package com.gachibook.host.profile;

import com.gachibook.common.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import org.hibernate.annotations.DynamicUpdate;

/** 호스트 (005 data-model 2장). 회원마다 하나이며 밖에서는 회원 번호로 가리킨다 */
@Entity
@DynamicUpdate
public class Host extends MutableEntity {

    @Column(nullable = false, updatable = false, unique = true)
    private long memberId;

    @Embedded
    private HostInfo info;

    private Long profileImageId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private HostStatus status;

    @Column(nullable = false)
    private Instant approvedAt;

    protected Host() {
    }

    /** 처음 입점한 호스트 */
    public Host(long memberId, HostInfo info, Instant approvedAt) {
        this.memberId = memberId;
        onboard(info, approvedAt);
    }

    /** 입점 승인. 그만둔 호스트도 같은 행을 되돌려 쓰며, 양식에 없는 프로필 사진은 그대로 둔다 (005 research R8) */
    public void onboard(HostInfo info, Instant approvedAt) {
        this.info = info;
        this.status = HostStatus.ACTIVE;
        this.approvedAt = approvedAt;
    }

    void changeProfile(HostInfo info, Long profileImageId) {
        this.info = info;
        this.profileImageId = profileImageId;
    }

    /** 활동명 변경 승인 */
    public void rename(String activityName) {
        this.info = info.withActivityName(activityName);
    }

    public void suspend() {
        this.status = HostStatus.SUSPENDED;
    }

    /** 정지 해제 */
    public void release() {
        this.status = HostStatus.ACTIVE;
    }

    /** 그만두기. 프로필은 다시 입점할 때를 위해 남긴다 (005 FR-008) */
    public void resign() {
        this.status = HostStatus.RESIGNED;
    }

    public long getMemberId() {
        return memberId;
    }

    public HostInfo getInfo() {
        return info;
    }

    /** 프로필 사진의 ID. 없으면 null */
    public Long getProfileImageId() {
        return profileImageId;
    }

    /** 호스트 센터를 쓸 수 있는지 여부 */
    public boolean isWorking() {
        return status != HostStatus.RESIGNED;
    }

    public HostStatus getStatus() {
        return status;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }
}
