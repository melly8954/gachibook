package com.gachibook.booking.link;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.image.ImageCleanupJob;
import com.gachibook.member.withdrawal.MemberPurgeJob;
import com.gachibook.member.withdrawal.MemberPurgeService;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import com.gachibook.support.ConcurrentRequests;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 예약이 있는 회원의 개인정보 삭제 (004 SC-001, 006 research R9, 008 research R10) */
class BookingPurgeTest extends BookingApiTestBase {

    @Autowired
    MemberPurgeJob job;

    @Autowired
    MemberPurgeService service;

    @Autowired
    ImageCleanupJob imageCleanup;

    private App host;
    private App guest;
    private long program;
    private long hostId;
    private long guestId;
    private long cancelled;
    private long rejected;
    private long othersCancelled;

    // 손님과 호스트가 쓴 사유 글이 모두 있고 활성 예약은 없는 상태
    @BeforeEach
    void data() throws Exception {
        host = host();
        guest = loggedIn(GUEST);
        hostId = memberId(EMAIL);
        guestId = memberId(GUEST);
        newMember("b@example.com");
        program = published(host, singleForm(ConfirmMode.APPROVAL));
        ProgramSchedule schedule = newSchedule(program, DAY.multipliedBy(10));
        cancelled = requestedBooking(GUEST, schedule, 2);
        expectOk(cancel(guest, cancelled, Map.of("reasonCode", "OTHER", "reasonText", "남궁지움의 사정")));
        rejected = requestedBooking(GUEST, schedule, 1);
        expectOk(process(host, rejected, "rejection", "남궁지움 님께"));
        othersCancelled = requestedBooking("b@example.com", schedule, 1);
        expectOk(cancel(again("b@example.com"), othersCancelled,
                Map.of("reasonCode", "OTHER", "reasonText", "다른 손님의 글")));
        ProgramSchedule empty = newSchedule(program, DAY.multipliedBy(11));
        expectOk(cancelSchedule(host, program, empty.getId(), "남궁지움의 사정", 0));
        expectOk(unpublish(host, program));
    }

    @Test
    void 손님을_지우면_그_손님의_예약에_있는_글만_비운다() throws Exception {
        expectOk(withdraw(guest));
        time.advance(Duration.ofDays(7));
        job.run();

        assertThat(historyOf(cancelled)).containsExactly("STATUS GUEST REQUESTED 2",
                "STATUS GUEST CANCELLED_BY_GUEST 2 OTHER");
        assertThat(historyOf(rejected).getLast()).isEqualTo("STATUS HOST REJECTED 1");
        assertThat(historyOf(othersCancelled).getLast()).endsWith("다른 손님의 글");
        assertThat(programValue(program, "price", Integer.class)).isEqualTo(PRICE);

        host = again(EMAIL);
        JsonNode seen = hostBooking(host, cancelled);
        assertThat(seen.get("guestName").isNull()).isTrue();
        assertThat(seen.at("/reason/code").asString()).isEqualTo("OTHER");
        assertThat(seen.at("/reason/text").isNull()).isTrue();
        assertThat(hostBooking(host, rejected).get("reason").isNull()).isTrue();
        assertThat(expectOk(host.get(HOST_BOOKINGS)).get("items")).hasSize(3);
    }

    @Test
    void 호스트를_지우면_예약에_필요한_것만_남긴다() throws Exception {
        long unbooked = created(host, titleOnly());
        newSchedule(unbooked, DAY);
        Map<String, Object> before = jdbc.sql("select * from program where id = ?").param(program).query().singleRow();
        expectOk(withdraw(host));
        time.advance(Duration.ofDays(7));
        job.run();

        Map<String, Object> row = jdbc.sql("select * from program where id = ?").param(program).query().singleRow();
        // 새 열이 더해져도 걸리게 남는 것만 적음
        assertThat(row.entrySet().stream().filter(column -> column.getValue() != null).map(Map.Entry::getKey))
                .containsExactlyInAnyOrder("id", "host_member_id", "title", "type", "duration_minutes", "status",
                        "first_published_at", "deleted_at", "version", "created_at", "updated_at");
        for (String same : List.of("host_member_id", "title", "type", "duration_minutes", "status",
                "first_published_at")) {
            assertThat(row.get(same)).as(same).isEqualTo(before.get(same));
        }
        assertThat(jdbc.sql("select id from program").query(Long.class).list()).containsExactly(program);
        assertThat(count("program_schedule")).isEqualTo(2);
        assertThat(count("schedule_session")).isEqualTo(2);
        assertThat(count("program_image")).isZero();
        assertThat(jdbc.sql("select count(*) from program_schedule where cancel_reason is not null")
                .query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("select count(*) from booking_history where reason_text is not null")
                .query(Integer.class).single()).isZero();
        imageCleanup.run();
        assertThat(count("stored_image")).isZero();

        guest = again(GUEST);
        JsonNode seen = booking(guest, cancelled);
        assertThat(seen.at("/program/title").asString()).isEqualTo("4주 도자기 정규반");
        assertThat(seen.at("/program/deleted").asBoolean()).isTrue();
        assertThat(seen.at("/program/coverImageUrl").isNull()).isTrue();
        assertThat(seen.get("roadAddress").isNull()).isTrue();
        assertThat(seen.at("/reason/code").asString()).isEqualTo("OTHER");
        assertThat(expectOk(guest.get(BOOKINGS + "?tab=CLOSED")).get("items")).hasSize(2);
    }

    @Test
    void 이미_삭제한_프로그램의_삭제_시각은_그대로다() throws Exception {
        expectNull(delete(host, program));
        var deletedAt = programValue(program, "deleted_at", java.sql.Timestamp.class);
        expectOk(withdraw(host));
        time.advance(Duration.ofDays(7));
        job.run();

        assertThat(programValue(program, "deleted_at", java.sql.Timestamp.class)).isEqualTo(deletedAt);
        assertThat(programValue(program, "price", Integer.class)).isNull();
    }

    @RepeatedTest(3)
    void 손님과_호스트를_동시에_지워도_교착이_없다() throws Exception {
        expectOk(withdraw(guest));
        expectOk(withdraw(host));
        time.advance(Duration.ofDays(7));

        ConcurrentRequests.together(List.<Callable<Void>>of(() -> purge(guestId), () -> purge(hostId)));

        assertThat(jdbc.sql("select count(*) from member where status = 'DELETED'").query(Integer.class).single())
                .isEqualTo(2);
        assertThat(jdbc.sql("select count(*) from booking_history where reason_text is not null")
                .query(Integer.class).single()).isZero();
    }

    private Void purge(long memberId) {
        service.purge(memberId);
        return null;
    }
}
