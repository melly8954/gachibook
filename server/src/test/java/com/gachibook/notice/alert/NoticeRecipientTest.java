package com.gachibook.notice.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/** 운영 안내 알림을 받는 회원과 저장 전에 보이는 인원 (010 FR-003, A-19, research R9) */
class NoticeRecipientTest extends NoticeAlertTestBase {

    private static final String COUNT = ADMIN + "/recipient-count";

    private long customer;
    private long host;
    private long suspended;
    private long resigned;

    @BeforeEach
    void members() {
        customer = newMember(GUEST).getId();
        host = newHost("host@example.com", "ACTIVE");
        suspended = newHost("suspended@example.com", "SUSPENDED");
        resigned = newHost("resigned@example.com", "RESIGNED");
        withdrawing(newMember("leaving@example.com").getId());
        withdrawing(newHost("leaving-host@example.com", "ACTIVE"));
        erase(newMember("deleted@example.com").getId());
    }

    private void withdrawing(long memberId) {
        jdbc.sql("""
                update member set status = 'WITHDRAWING', withdrawn_at = now(), deletion_scheduled_at = now()
                 where id = ?""").param(memberId).update();
    }

    private List<Long> notified(String audience) throws Exception {
        clearNotifications();
        created(with(form(PUBLISH_NOW), "audience", audience));
        job.run();
        return jdbc.sql("select member_id from notification order by member_id").query(Long.class).list();
    }

    private int counted(String audience) throws Exception {
        return expectOk(content.get(COUNT + "?audience=" + audience)).get("count").asInt();
    }

    @Test
    void 전체_공지는_탈퇴_유예를_뺀_모든_회원이_받는다() throws Exception {
        assertThat(notified("ALL")).containsExactly(customer, host, suspended, resigned);
        assertThat(counted("ALL")).isEqualTo(4);
    }

    @Test
    void 호스트_대상은_호스트와_정지된_호스트만_받는다() throws Exception {
        assertThat(notified("HOST")).containsExactly(host, suspended);
        assertThat(counted("HOST")).isEqualTo(2);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"CONTENT", "SUPER_ADMIN"})
    void 콘텐츠_담당과_최고_관리자가_인원을_본다(Role role) throws Exception {
        expectOk(staff(role).get(COUNT + "?audience=ALL"));
    }

    @Test
    void 운영_담당과_회원은_인원을_볼_수_없다() throws Exception {
        expectError(staff(Role.OPERATIONS).get(COUNT + "?audience=ALL"), 403, "FORBIDDEN");
        expectError(again(GUEST).get(COUNT + "?audience=ALL"), 401, "UNAUTHENTICATED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "?audience=GUEST"})
    void 대상이_없거나_모르는_값이면_거절한다(String query) throws Exception {
        assertThat(content.get(COUNT + query).statusCode()).isEqualTo(400);
    }
}
