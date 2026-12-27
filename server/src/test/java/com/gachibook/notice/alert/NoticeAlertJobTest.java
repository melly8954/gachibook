package com.gachibook.notice.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 운영 안내 공지의 알림 (010 FR-003, 시나리오 4, research R9) */
class NoticeAlertJobTest extends NoticeAlertTestBase {

    // 기반이 정한 지금은 2027년 1월 5일 낮 12시(한국 시각)
    private static final Instant TOMORROW_9 = Instant.parse("2027-01-06T00:00:00Z");
    private static final String OTHER = "other@example.com";

    @Autowired
    NoticeAlertSender sender;

    @BeforeEach
    void recipients() {
        newMember(GUEST);
        newMember(OTHER);
    }

    @AfterEach
    void removeTrigger() {
        jdbc.sql("drop trigger if exists fail_notification on notification").update();
        jdbc.sql("drop function if exists fail_notification").update();
    }

    private void runAt(Instant at) {
        time.setTo(at);
        job.run();
    }

    // 로그인은 10분 동안만 쓸 수 있어 시계를 옮긴 뒤 새로 만듦
    private void loginAgain() {
        content = staff(Role.CONTENT);
    }

    @Test
    void 예약한_시각부터_모든_회원에게_한_번만_알린다() throws Exception {
        JsonNode notice = created(form(at(TOMORROW_9)));
        long id = id(notice);
        assertThat(notice.get("notifyDue").asBoolean()).isTrue();
        assertThat(notice.get("notifiedAt").isNull()).isTrue();

        runAt(TOMORROW_9.minusMillis(1));
        assertThat(count("notification")).isZero();

        runAt(TOMORROW_9);
        job.run();
        runAt(TOMORROW_9.plusSeconds(60));
        loginAgain();
        JsonNode edited = updated(id, with(form(null), "title", "고친 제목"));
        job.run();

        assertThat(edited.get("notifyDue").asBoolean()).isFalse();
        assertThat(Instant.parse(edited.get("notifiedAt").asString())).isEqualTo(TOMORROW_9);
        assertThat(count("notification")).isEqualTo(2);
        for (String email : List.of(GUEST, OTHER)) {
            assertThat(notificationsOf(email)).singleElement().satisfies(saved -> {
                assertThat(saved.inbox()).isEqualTo("CUSTOMER");
                assertThat(saved.kind()).isEqualTo("NOTICE");
                assertThat(saved.message()).isEqualTo("서비스 점검 안내 공지가 올라왔어요.");
                assertThat(saved.detail()).isNull();
                assertThat(saved.targetPath()).isEqualTo("/notices/" + id);
                assertThat(saved.pushStatus()).isEqualTo("WAITING");
            });
        }
    }

    @Test
    void 호스트_대상은_호스트_알림함에_알린다() throws Exception {
        long host = newHost("host@example.com", "ACTIVE");
        long id = id(created(with(form(PUBLISH_NOW), "audience", "HOST")));

        job.run();

        assertThat(count("notification")).isEqualTo(1);
        assertThat(notificationsOf(host)).singleElement().satisfies(saved -> {
            assertThat(saved.inbox()).isEqualTo("HOST");
            assertThat(saved.kind()).isEqualTo("HOST_NOTICE");
            assertThat(saved.targetPath()).isEqualTo("/host/notices?open=" + id);
        });
    }

    @Test
    void 운영_안내가_아니거나_게시한_뒤에_켜면_알리지_않는다() throws Exception {
        long id = id(created(with(form(PUBLISH_NOW), "operational", false)));
        job.run();

        assertThat(updated(id, form(null)).get("notifyDue").asBoolean()).isFalse();
        job.run();
        // 숨긴 동안 켜도 같음
        hidden(id);
        updated(id, with(form(null), "operational", false));
        updated(id, form(null));
        shown(id);
        job.run();

        assertThat(count("notification")).isZero();
    }

    @Test
    void 보내기_전에_되돌리거나_운영_안내를_끄면_알리지_않는다() throws Exception {
        long draft = id(created(form(at(TOMORROW_9))));
        assertThat(updated(draft, form(DRAFT)).get("notifyDue").asBoolean()).isFalse();
        long unmarked = id(created(form(at(TOMORROW_9))));
        updated(unmarked, with(form(at(TOMORROW_9)), "operational", false));
        long unmarkedLater = id(created(form(PUBLISH_NOW)));
        updated(unmarkedLater, with(form(null), "operational", false));
        // 껐다가 다시 켜도 게시한 뒤이므로 보내지 않음
        updated(unmarkedLater, form(null));

        job.run();
        runAt(TOMORROW_9);

        assertThat(count("notification")).isZero();
    }

    @Test
    void 작성_중이던_공지는_게시하면_알린다() throws Exception {
        JsonNode draft = created(form(DRAFT));
        assertThat(draft.get("notifyDue").asBoolean()).isFalse();
        updated(id(draft), form(PUBLISH_NOW));

        job.run();

        assertThat(count("notification")).isEqualTo(2);
    }

    @Test
    void 나가기_전에_숨기면_다시_보인_뒤에_한_번_알린다() throws Exception {
        long id = id(created(form(PUBLISH_NOW)));
        hidden(id);
        job.run();
        assertThat(count("notification")).isZero();
        assertThat(detail(id).get("notifyDue").asBoolean()).isTrue();

        shown(id);
        job.run();
        assertThat(count("notification")).isEqualTo(2);

        hidden(id);
        shown(id);
        job.run();
        assertThat(count("notification")).isEqualTo(2);
    }

    // 001 FR-022: 아무도 고치지 않은 공지에서 충돌이 나지 않아야 함
    @Test
    void 알림을_보내도_버전과_수정_시각이_그대로다() throws Exception {
        JsonNode notice = created(form(PUBLISH_NOW));
        String updatedAt = "select updated_at::text from notice";
        String before = jdbc.sql(updatedAt).query(String.class).single();

        time.advance(Duration.ofSeconds(30));
        job.run();

        assertThat(jdbc.sql(updatedAt).query(String.class).single()).isEqualTo(before);
        assertThat(detail(id(notice)).get("notifiedAt").isNull()).isFalse();
        expectOk(changeVisibility(id(notice), "hide", notice.get("version").asLong()));
    }

    @Test
    void 동시에_두_번_돌아도_한_번만_알린다() throws Exception {
        created(form(PUBLISH_NOW));
        Callable<Void> run = () -> {
            job.run();
            return null;
        };

        ConcurrentRequests.together(List.of(run, run));

        assertThat(count("notification")).isEqualTo(2);
    }

    @Test
    void 보내려는_사이에_숨기면_알리지_않는다() throws Exception {
        long id = id(created(form(PUBLISH_NOW)));

        ConcurrentRequests.duringUncommitted(dataSource,
                Sql.of("update notice set status = 'HIDDEN' where id = " + id), () -> {
                    sender.send(id);
                    return null;
                });

        assertThat(count("notification")).isZero();
        assertThat(detail(id).get("notifyDue").asBoolean()).isTrue();
    }

    @Test
    void 한_건이_실패해도_나머지는_알리고_다음_번에_다시_한다() throws Exception {
        newHost("host@example.com", "ACTIVE");
        long failing = id(created(with(form(PUBLISH_NOW), "audience", "HOST")));
        long other = id(created(form(PUBLISH_NOW)));
        jdbc.sql("""
                create function fail_notification() returns trigger language plpgsql as $$
                begin raise exception 'fail'; end $$""").update();
        jdbc.sql("create trigger fail_notification before insert on notification for each row "
                + "when (new.kind = 'HOST_NOTICE') execute function fail_notification()").update();

        job.run();
        assertThat(count("notification")).isEqualTo(3);
        assertThat(detail(other).get("notifiedAt").isNull()).isFalse();
        assertThat(detail(failing).get("notifiedAt").isNull()).isTrue();
        assertThat(detail(failing).get("notifyDue").asBoolean()).isTrue();

        removeTrigger();
        job.run();
        assertThat(count("notification")).isEqualTo(4);
    }

    // 010 research R9: 받을 회원이 없어도 끝난 것으로 적어 되풀이하지 않음
    @Test
    void 받을_회원이_없으면_보낸_것으로_끝낸다() throws Exception {
        long id = id(created(with(form(PUBLISH_NOW), "audience", "HOST")));

        job.run();
        newHost("host@example.com", "ACTIVE");
        job.run();

        assertThat(detail(id).get("notifyDue").asBoolean()).isFalse();
        assertThat(count("notification")).isZero();
    }
}
