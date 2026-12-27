package com.gachibook.notice;

import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.notice.NoticeForm.Publish;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공지의 변경 (010 FR-003, A-19)
 *
 * <p>012가 같은 트랜잭션에 작업 기록을 더할 수 있게 변경은 공개 메서드에서만 하고, 메서드 하나가 트랜잭션 하나다.
 */
@Service
public class NoticeService {

    // DB와 응답이 함께 다룰 수 있는 마지막 시각
    private static final Instant LAST_PUBLISH_AT = Instant.parse("9999-12-31T00:00:00Z");

    private final NoticeRepository notices;
    private final NoticeImages images;
    private final Clock clock;

    public NoticeService(NoticeRepository notices, NoticeImages images, Clock clock) {
        this.notices = notices;
        this.images = images;
        this.clock = clock;
    }

    /** 등록 */
    @Transactional
    public AdminNotice create(NoticeForm form) {
        Instant now = clock.instant();
        if (form.publish() == null) {
            throw publishMissing();
        }
        Notice notice = new Notice(form.title(), form.body(), form.audience(), form.pinned(), form.operational(),
                images.lockAttachable(form.body()));
        apply(form.publish(), notice, now);
        return save(notice, now);
    }

    /** 수정. 게시한 뒤에는 게시 시각과 상태를 바꾸지 않는다 */
    @Transactional
    public AdminNotice update(long id, NoticeForm form) {
        if (form.version() == null) {
            throw invalid("version", "화면에서 본 버전이 필요합니다.");
        }
        Notice notice = lock(id);
        Instant now = clock.instant();
        if (form.publish() != null) {
            notice.requireUnpublished(now);
        }
        VersionCheck.requireSame(notice, form.version());
        if (form.publish() == null && notice.isUnpublished(now)) {
            throw publishMissing();
        }
        notice.write(form.title(), form.body(), form.audience(), form.pinned(), form.operational(),
                images.lockAttachable(form.body()));
        // 알림을 보낼지는 새로 쓴 운영 안내 여부로 정하므로 쓴 다음에 함 (010 research R9)
        if (form.publish() != null) {
            apply(form.publish(), notice, now);
        }
        return save(notice, now);
    }

    /** 숨김 */
    @Transactional
    public AdminNotice hide(long id, long version) {
        Notice notice = lock(id);
        Instant now = clock.instant();
        // 버전도 다르면 상태가 맞지 않는 것을 먼저 알림 (010 home-api 4장)
        notice.hide(now);
        VersionCheck.requireSame(notice, version);
        return save(notice, now);
    }

    /** 다시 보이기 */
    @Transactional
    public AdminNotice show(long id, long version) {
        Notice notice = lock(id);
        Instant now = clock.instant();
        notice.show(now);
        VersionCheck.requireSame(notice, version);
        return save(notice, now);
    }

    /** 게시 전 공지의 삭제 */
    @Transactional
    public void delete(long id, long version) {
        Notice notice = lock(id);
        notice.requireUnpublished(clock.instant());
        VersionCheck.requireSame(notice, version);
        notices.delete(notice);
    }

    // 잠금을 기다리는 동안 게시 시각이 될 수 있어, 부르는 쪽은 잠근 뒤에 지금 시각을 구함 (010 research R3)
    private Notice lock(long id) {
        return notices.findForUpdate(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    // 응답에 올라간 버전을 담기 위해 먼저 저장
    private AdminNotice save(Notice notice, Instant now) {
        notices.saveAndFlush(notice);
        return AdminNotice.of(notice, images.find(notice.getImageIds()), now);
    }

    private static void apply(Publish publish, Notice notice, Instant now) {
        switch (publish.mode()) {
            case DRAFT -> notice.saveAsDraft(now);
            // DB는 마이크로초로 반올림하므로 지금보다 뒤로 저장되지 않게 자름
            case NOW -> notice.publish(now.truncatedTo(ChronoUnit.MICROS), now);
            case SCHEDULED -> notice.publish(scheduledAt(publish.at(), now), now);
        }
    }

    private static Instant scheduledAt(Instant at, Instant now) {
        if (at == null) {
            throw invalid("publish.at", "게시 시각을 골라 주세요.");
        }
        if (at.isAfter(LAST_PUBLISH_AT)) {
            throw invalid("publish.at", "게시 시각을 다시 골라 주세요.");
        }
        Instant stored = at.truncatedTo(ChronoUnit.MICROS);
        if (!stored.isAfter(now)) {
            throw invalid("publish.at", "게시 시각은 지금보다 뒤로 골라 주세요.");
        }
        return stored;
    }

    private static BusinessException publishMissing() {
        return invalid("publish", "게시 방법을 골라 주세요.");
    }

    private static BusinessException invalid(String field, String message) {
        return BusinessException.invalidFields(List.of(new ApiError.FieldError(field, message)));
    }
}
