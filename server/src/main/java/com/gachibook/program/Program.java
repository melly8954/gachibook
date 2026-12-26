package com.gachibook.program;

import com.gachibook.common.persistence.MutableEntity;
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
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.DynamicUpdate;

/** 프로그램 (006 data-model 1장) */
@Entity
@DynamicUpdate
public class Program extends MutableEntity {

    @Column(nullable = false, updatable = false)
    private long hostMemberId;

    @Embedded
    private ProgramContent content;

    // 주소를 정하지 않았으면 null
    @Embedded
    private ProgramPlace place;

    // 이 목록만 바뀌어도 프로그램의 버전과 수정 시각이 오른다 (006 research R8)
    @ElementCollection
    @CollectionTable(name = "program_image", joinColumns = @JoinColumn(name = "program_id"))
    @OrderBy("position")
    private List<ProgramImage> images = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ProgramStatus status;

    private Instant firstPublishedAt;

    // 값이 있으면 운영자 비공개. 011이 적는다
    @Column(length = 500)
    private String operatorHiddenReason;

    private Instant deletedAt;

    protected Program() {
    }

    /** 작성 중 프로그램 */
    public Program(long hostMemberId, ProgramContent content, ProgramPlace place, List<Long> imageIds) {
        this.hostMemberId = hostMemberId;
        this.status = ProgramStatus.DRAFT;
        write(content, place, imageIds);
    }

    /** @param imageIds 보이는 순서. 첫 번째가 대표 사진이다 */
    void write(ProgramContent content, ProgramPlace place, List<Long> imageIds) {
        this.content = content;
        this.place = place;
        images.clear();
        for (int i = 0; i < imageIds.size(); i++) {
            images.add(new ProgramImage(i, imageIds.get(i)));
        }
    }

    void publish(Instant now) {
        this.status = ProgramStatus.PUBLIC;
        if (firstPublishedAt == null) {
            this.firstPublishedAt = now;
        }
    }

    void unpublish() {
        this.status = ProgramStatus.PRIVATE;
    }

    void markDeleted(Instant now) {
        this.deletedAt = now;
    }

    /** 호스트의 개인정보를 지울 때 지난 예약에 필요한 것만 남기기 (006 FR-010, research R9) */
    void keepRecordOnly(Instant now) {
        write(content.toRecord(), null, List.of());
        this.operatorHiddenReason = null;
        if (deletedAt == null) {
            this.deletedAt = now;
        }
    }

    public long getHostMemberId() {
        return hostMemberId;
    }

    public ProgramContent getContent() {
        return content;
    }

    public ProgramPlace getPlace() {
        return place;
    }

    public List<Long> getImageIds() {
        return images.stream().map(ProgramImage::getImageId).toList();
    }

    public ProgramStatus getStatus() {
        return status;
    }

    public ProgramDisplayStatus getDisplayStatus() {
        return operatorHiddenReason == null ? ProgramDisplayStatus.valueOf(status.name())
                : ProgramDisplayStatus.OPERATOR_HIDDEN;
    }

    /** 한 번이라도 공개한 프로그램인지 여부 */
    public boolean wasPublished() {
        return firstPublishedAt != null;
    }

    public String getOperatorHiddenReason() {
        return operatorHiddenReason;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }
}
