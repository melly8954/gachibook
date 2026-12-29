package com.gachibook.host.profile;

import com.gachibook.common.persistence.MutableEntity;
import com.gachibook.common.time.ClockConfig;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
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

    // 이 목록만 바뀌어도 호스트의 버전이 오른다
    @ElementCollection
    @CollectionTable(name = "host_space_image", joinColumns = @JoinColumn(name = "host_id"))
    @OrderBy("sortOrder")
    private List<HostSpaceImage> spaceImages = new ArrayList<>();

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

    /** 입점 승인. 그만둔 호스트도 같은 행을 되돌려 쓰며, 양식에 없는 프로필 사진과 공간 사진은 그대로 둔다 (005 research R8) */
    public void onboard(HostInfo info, Instant approvedAt) {
        this.info = info;
        this.status = HostStatus.ACTIVE;
        this.approvedAt = approvedAt;
    }

    /** @param spaceImageIds 보이는 순서 */
    void changeProfile(HostInfo info, Long profileImageId, List<Long> spaceImageIds) {
        this.info = info;
        this.profileImageId = profileImageId;
        // 바뀌지 않은 목록을 다시 쓰면 고치지 않은 저장에도 버전이 오름
        if (!spaceImageIds.equals(getSpaceImageIds())) {
            spaceImages.clear();
            for (int i = 0; i < spaceImageIds.size(); i++) {
                spaceImages.add(new HostSpaceImage(i, spaceImageIds.get(i)));
            }
        }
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

    /** 공간 사진의 ID. 보이는 순서다 */
    public List<Long> getSpaceImageIds() {
        return spaceImages.stream().map(HostSpaceImage::getImageId).toList();
    }

    /** 활동을 시작한 KST 달. 승인일은 다시 입점하면 바뀌므로 행을 만든 때를 쓴다 (005 data-model 2장) */
    public YearMonth getActiveSince() {
        return YearMonth.from(getCreatedAt().atZone(ClockConfig.KST));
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
