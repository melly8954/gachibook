package com.gachibook.notification.core;

import com.gachibook.member.account.MemberRepository;
import com.gachibook.member.account.MemberStatus;
import com.gachibook.notification.inbox.NotificationSettingRepository;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 알림함에 넣기 (009 FR-001, FR-002, research R1)
 *
 * <p>사건을 처리하는 트랜잭션에서 부른다. 사건이 되돌려지면 알림도 남지 않는다. 여기서 바깥으로 보내지 않는다.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class NotificationRecorder {

    private final JdbcClient jdbc;
    private final MemberRepository members;
    private final NotificationSettingRepository settings;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public NotificationRecorder(JdbcClient jdbc, MemberRepository members, NotificationSettingRepository settings,
            ApplicationEventPublisher events, Clock clock) {
        this.jdbc = jdbc;
        this.members = members;
        this.settings = settings;
        this.events = events;
        this.clock = clock;
    }

    /** 회원의 알림함에 저장. 개인정보를 지운 회원이거나 이미 만든 알림이면 아무것도 하지 않는다 */
    public void record(long memberId, NotificationMessage message) {
        if (!members.existsByIdAndStatusNot(memberId, MemberStatus.DELETED)) {
            return;
        }
        // 유일 제약을 어기는 오류가 나면 사건의 트랜잭션을 더 쓸 수 없으므로 겹치면 넘어가게 함 (009 research R10)
        Optional<Long> id = jdbc.sql("""
                insert into notification (member_id, inbox, kind, message, detail, target_path, booking_id,
                                          announcement_id, dedupe_key, push_status, created_at)
                values (:memberId, :inbox, :kind, :message, :detail, :targetPath, :bookingId, :announcementId, :dedupeKey,
                        :pushStatus, :createdAt)
                on conflict (dedupe_key) do nothing returning id""")
                .param("memberId", memberId).param("inbox", message.kind().getInbox().name())
                .param("kind", message.kind().name()).param("message", message.message())
                .param("detail", message.detail()).param("targetPath", message.targetPath())
                .param("bookingId", message.bookingId()).param("announcementId", message.announcementId())
                .param("dedupeKey", message.dedupeKey())
                .param("pushStatus", pushStatusOf(memberId, message.kind()).name())
                .param("createdAt", Timestamp.from(clock.instant())).query(Long.class).optional();
        id.ifPresent(saved -> events.publishEvent(new NotificationSaved(saved, memberId)));
    }

    private PushStatus pushStatusOf(long memberId, NotificationKind kind) {
        boolean off = kind.isPushOptional()
                && settings.findById(memberId).filter(setting -> !setting.isPushOn(kind)).isPresent();
        return off ? PushStatus.NONE : PushStatus.WAITING;
    }
}
