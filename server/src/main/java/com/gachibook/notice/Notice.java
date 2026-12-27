package com.gachibook.notice;

import com.gachibook.common.persistence.AlreadyProcessedException;
import com.gachibook.common.persistence.MutableEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/** 공지. 상태는 전이 메서드로만 바뀐다 (010 data-model 1장) */
@Entity
public class Notice extends MutableEntity {

    static final int TITLE_MAX_LENGTH = 100;
    static final int BODY_MAX_LENGTH = 50_000;

    @Column(nullable = false, length = TITLE_MAX_LENGTH)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private NoticeAudience audience;

    @Column(nullable = false)
    private boolean pinned;

    @Column(nullable = false)
    private boolean operational;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private NoticeStatus status;

    // 작성 중이면 null
    private Instant publishAt;

    // 본문에 있는 사진의 번호. 사진 정리와 응답에 쓴다 (010 research R6)
    @ElementCollection
    @CollectionTable(name = "notice_image", joinColumns = @JoinColumn(name = "notice_id"))
    @Column(name = "image_id", nullable = false)
    private Set<Long> imageIds = new HashSet<>();

    protected Notice() {
    }

    /** 작성 중 공지 */
    Notice(String title, String body, NoticeAudience audience, boolean pinned, boolean operational,
            Set<Long> imageIds) {
        this.status = NoticeStatus.DRAFT;
        write(title, body, audience, pinned, operational, imageIds);
    }

    void write(String title, String body, NoticeAudience audience, boolean pinned, boolean operational,
            Set<Long> imageIds) {
        this.title = title;
        this.body = body;
        this.audience = audience;
        this.pinned = pinned;
        this.operational = operational;
        this.imageIds.retainAll(imageIds);
        this.imageIds.addAll(imageIds);
    }

    void saveAsDraft(Instant now) {
        requireUnpublished(now);
        this.status = NoticeStatus.DRAFT;
        this.publishAt = null;
    }

    /** @param at 지금이면 바로 게시, 뒤이면 게시 예약 */
    void publish(Instant at, Instant now) {
        requireUnpublished(now);
        this.status = NoticeStatus.PUBLISHED;
        this.publishAt = at;
    }

    void hide(Instant now) {
        require(statusAt(now) == NoticeDisplayStatus.PUBLISHED, now);
        this.status = NoticeStatus.HIDDEN;
    }

    void show(Instant now) {
        require(status == NoticeStatus.HIDDEN, now);
        this.status = NoticeStatus.PUBLISHED;
    }

    /** 한 번 게시된 공지는 지우거나 게시 시각을 바꿀 수 없다 (010 research R3) */
    void requireUnpublished(Instant now) {
        require(isUnpublished(now), now);
    }

    boolean isUnpublished(Instant now) {
        NoticeDisplayStatus current = statusAt(now);
        return current == NoticeDisplayStatus.DRAFT || current == NoticeDisplayStatus.SCHEDULED;
    }

    NoticeDisplayStatus statusAt(Instant now) {
        return NoticeDisplayStatus.of(status, publishAt, now);
    }

    private void require(boolean allowed, Instant now) {
        if (!allowed) {
            throw new AlreadyProcessedException(statusAt(now));
        }
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public NoticeAudience getAudience() {
        return audience;
    }

    public boolean isPinned() {
        return pinned;
    }

    public boolean isOperational() {
        return operational;
    }

    public Instant getPublishAt() {
        return publishAt;
    }

    public Set<Long> getImageIds() {
        return Set.copyOf(imageIds);
    }
}
