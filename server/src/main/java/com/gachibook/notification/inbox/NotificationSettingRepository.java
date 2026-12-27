package com.gachibook.notification.inbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** 푸시 설정. 처음 저장이 겹쳐도 되고 다른 칸을 건드리지 않게 칸마다 한 문장으로 저장한다 */
public interface NotificationSettingRepository extends JpaRepository<NotificationSetting, Long> {

    @Modifying
    @Query(value = """
            insert into notification_setting (member_id, session_reminder_push) values (:memberId, :on)
            on conflict (member_id) do update set session_reminder_push = excluded.session_reminder_push""",
            nativeQuery = true)
    void saveSessionReminderPush(long memberId, boolean on);

    @Modifying
    @Query(value = """
            insert into notification_setting (member_id, due_soon_push) values (:memberId, :on)
            on conflict (member_id) do update set due_soon_push = excluded.due_soon_push""", nativeQuery = true)
    void saveDueSoonPush(long memberId, boolean on);

    @Modifying
    @Query(value = "delete from notification_setting where member_id = :memberId", nativeQuery = true)
    void deleteByMemberId(long memberId);
}
