package com.gachibook.notification.device;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationDeviceRepository {

    private final JdbcClient jdbc;

    public NotificationDeviceRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** 로그인 기록에 등록. 부르기 전에 로그인 기록을 잠가야 같은 로그인의 등록이 겹치지 않는다 */
    void save(UUID sessionId, DeviceChannel channel, String address, String p256dh, String auth, Instant now) {
        // 보내던 푸시의 결과가 새 주소의 등록을 지우지 않게 번호를 이어 쓰지 않음
        jdbc.sql("""
                delete from notification_device
                 where session_id = :sessionId and channel = :channel and address <> :address""")
                .param("sessionId", sessionId).param("channel", channel.name()).param("address", address).update();
        // 009 research R5: 한 기기에서 로그인한 사람이 바뀌면 앞사람의 알림이 가지 않게 옮김
        jdbc.sql("""
                insert into notification_device (session_id, channel, address, p256dh, auth, created_at)
                values (:sessionId, :channel, :address, :p256dh, :auth, :now)
                on conflict (address) do update
                   set session_id = excluded.session_id, channel = excluded.channel, p256dh = excluded.p256dh,
                       auth = excluded.auth""")
                .param("sessionId", sessionId).param("channel", channel.name()).param("address", address)
                .param("p256dh", p256dh).param("auth", auth).param("now", Timestamp.from(now)).update();
    }

    /** 회원들의 기기. 로그인이 이미 끝난 기기도 들어 있을 수 있다 */
    public List<NotificationDevice> findByMemberIds(Collection<Long> memberIds) {
        return jdbc.sql("""
                select d.id, d.session_id, d.channel, d.address, d.p256dh, d.auth from notification_device d
                  join member_session s on s.id = d.session_id where s.member_id in (:memberIds) order by d.id""")
                .param("memberIds", memberIds).query(NotificationDevice.class).list();
    }

    public List<NotificationDevice> findByIds(Collection<Long> ids) {
        return jdbc.sql("""
                select id, session_id, channel, address, p256dh, auth from notification_device where id in (:ids)""")
                .param("ids", ids).query(NotificationDevice.class).list();
    }

    /** 푸시 서버가 없어졌다고 알린 기기 지우기. 서로 기다리지 않게 번호 순서로 잠근다 */
    public void deleteByIds(Collection<Long> ids) {
        jdbc.sql("""
                delete from notification_device where id in (
                    select id from notification_device where id in (:ids) order by id for update)""")
                .param("ids", ids).update();
    }
}
