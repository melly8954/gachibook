package com.gachibook.notice.alert;

import com.gachibook.notice.NoticeAudience;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 운영 안내 알림을 받는 회원 (010 FR-003, research R9). 보내기와 인원 세기가 같은 조건을 쓴다 */
@Component
public class NoticeRecipients {

    // 탈퇴 유예 중인 회원은 로그인할 수 없으므로 뺌
    private static final String MEMBERS = " from member m where m.status = 'ACTIVE'";
    private static final String HOSTS = MEMBERS
            + " and exists (select 1 from host h where h.member_id = m.id and h.status in ('ACTIVE', 'SUSPENDED'))";

    private final JdbcClient jdbc;

    public NoticeRecipients(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** 받는 회원의 번호 */
    public List<Long> findIds(NoticeAudience audience) {
        return jdbc.sql("select m.id" + from(audience) + " order by m.id").query(Long.class).list();
    }

    /** 받는 회원의 수 */
    public long count(NoticeAudience audience) {
        return jdbc.sql("select count(*)" + from(audience)).query(Long.class).single();
    }

    private static String from(NoticeAudience audience) {
        return switch (audience) {
            case ALL -> MEMBERS;
            case HOST -> HOSTS;
        };
    }
}
