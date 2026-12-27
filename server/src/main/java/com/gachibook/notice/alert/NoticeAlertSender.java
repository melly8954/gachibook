package com.gachibook.notice.alert;

import com.gachibook.notice.Notice;
import com.gachibook.notice.NoticeRepository;
import com.gachibook.notification.core.NotificationMessage;
import com.gachibook.notification.core.NotificationRecorder;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 운영 안내 공지 한 건의 알림 (010 FR-003, research R9) */
@Service
public class NoticeAlertSender {

    private final NoticeRepository notices;
    private final NoticeRecipients recipients;
    private final NotificationRecorder recorder;
    private final Clock clock;

    public NoticeAlertSender(NoticeRepository notices, NoticeRecipients recipients, NotificationRecorder recorder,
            Clock clock) {
        this.notices = notices;
        this.recipients = recipients;
        this.recorder = recorder;
        this.clock = clock;
    }

    /** 대상 회원 모두의 알림함에 넣기. 고른 뒤에 숨기거나 다른 서버가 보냈을 수 있어 공지를 잠근 다음 다시 본다 */
    @Transactional
    public void send(long noticeId) {
        Instant now = clock.instant();
        notices.findForUpdate(noticeId).filter(notice -> notice.isAlertDue(now)).ifPresent(notice -> {
            recorder.recordAll(recipients.findIds(notice.getAudience()), messageOf(notice));
            notices.markNotified(noticeId, now);
        });
    }

    private static NotificationMessage messageOf(Notice notice) {
        return switch (notice.getAudience()) {
            case ALL -> NotificationMessage.notice(notice.getId(), notice.getTitle());
            case HOST -> NotificationMessage.hostNotice(notice.getId(), notice.getTitle());
        };
    }
}
