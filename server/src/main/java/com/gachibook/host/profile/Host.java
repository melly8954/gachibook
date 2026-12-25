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

    /** 입점 승인. 그만둔 호스트도 같은 행을 되돌려 쓴다 (005 research R8) */
    public void onboard(HostInfo info, Instant approvedAt) {
        this.info = info;
        this.status = HostStatus.ACTIVE;
        this.approvedAt = approvedAt;
    }

    public long getMemberId() {
        return memberId;
    }

    public HostInfo getInfo() {
        return info;
    }

    public HostStatus getStatus() {
        return status;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }
}
