package com.gachibook.program.schedule;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ProgramApiTestBase;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 회차의 수와 일시 (006 FR-002, FR-004, research R4). 소요 시간은 150분, 예약 마감은 따로 적지 않으면 0시간이다 */
class ScheduleSessionRuleTest extends ProgramApiTestBase {

    // 2027-01-05 12:00(KST)의 1년 뒤 같은 시각
    private static final String YEAR_LATER = "2028-01-05T12:00:00+09:00";

    private App host;
    private long course;
    private long single;

    @BeforeEach
    void programs() throws Exception {
        host = host();
        Map<String, Object> form = with(fullForm(), "bookingCloseHours", 0);
        course = created(host, form);
        single = created(host, with(form, "type", "SINGLE"));
    }

    @Test
    void 단회형은_회차가_하나다() throws Exception {
        expectCreated(createSchedule(host, single, scheduleForm(days(1))));
        expectInvalid(createSchedule(host, single, scheduleForm(days(1), days(2))), "sessions");
        expectInvalid(createSchedule(host, single, scheduleForm()), "sessions");
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 4, 100})
    void 과정형은_회차가_둘_이상이다(int count) throws Exception {
        assertThat(expectCreated(createSchedule(host, course, daily(count))).get("sessions")).hasSize(count);
        // 회차가 여러 개여도 일정은 하나 (시나리오 2)
        assertThat(count("program_schedule")).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 101})
    void 과정형의_회차_수가_벗어나면_거절한다(int count) throws Exception {
        expectInvalid(createSchedule(host, course, daily(count)), "sessions");
        assertThat(count("program_schedule")).isZero();
    }

    @Test
    void 첫_회차는_지금보다_뒤이고_1년_안이다() throws Exception {
        expectInvalid(createSchedule(host, single, scheduleForm(Duration.ZERO)), "sessions[0].startAt");
        expectInvalid(createSchedule(host, single, scheduleForm(Duration.ofMinutes(-1))), "sessions[0].startAt");
        expectInvalid(at(single, "2028-01-05T12:01:00+09:00"), "sessions[0].startAt");

        expectCreated(createSchedule(host, single, scheduleForm(Duration.ofMinutes(1))));
        expectCreated(at(single, YEAR_LATER));
        expectCreated(at(course, YEAR_LATER, "2028-06-01T12:00:00+09:00"));
    }

    @Test
    void 예약_마감이_이미_지난_일시는_등록할_수_있는_시각과_함께_거절한다() throws Exception {
        long program = created(host, with(with(fullForm(), "type", "SINGLE"), "bookingCloseHours", 3));
        for (Duration after : List.of(Duration.ofHours(-1), Duration.ofHours(1), Duration.ofHours(3))) {
            assertThat(messageOf(createSchedule(host, program, scheduleForm(after))))
                    .isEqualTo("예약 마감(첫 회차 시작 3시간 전)이 이미 지난 일시예요. 2027-01-05 15:01부터 등록할 수 있어요.");
        }

        long id = expectCreated(createSchedule(host, program, scheduleForm(Duration.ofMinutes(181))))
                .get("id").asLong();
        // 등록한 뒤 일시를 옮길 때도 같고, 정원만 고칠 때는 확인하지 않음
        expectInvalid(updateSchedule(host, program, id, scheduleForm(Duration.ofHours(2)), 0), "sessions[0].startAt");
        Map<String, Object> same = scheduleForm(Duration.ofMinutes(181));
        time.advance(Duration.ofMinutes(1));
        expectOk(updateSchedule(host, program, id, with(same, "capacity", 20), 0));
    }

    @Test
    void 안내한_시각은_분의_중간에도_그대로_등록된다() throws Exception {
        long program = created(host, with(with(fullForm(), "type", "SINGLE"), "bookingCloseHours", 3));
        time.advance(Duration.ofSeconds(30));

        assertThat(messageOf(at(program, "2027-01-05T15:00:00+09:00"))).contains("2027-01-05 15:01부터");
        expectCreated(at(program, "2027-01-05T15:01:00+09:00"));
    }

    @Test
    void 예약_마감이_비어_있으면_지금보다_뒤이기만_하면_된다() throws Exception {
        long draft = created(host, with(with(titleOnly(), "durationMinutes", 60), "type", "SINGLE"));
        jdbc.sql("update program set booking_close_hours = null where id = ?").param(draft).update();

        expectInvalid(createSchedule(host, draft, scheduleForm(Duration.ZERO)), "sessions[0].startAt");
        expectCreated(createSchedule(host, draft, scheduleForm(Duration.ofMinutes(1))));
    }

    @Test
    void 윤일에는_다음_해_2월_말일까지다() throws Exception {
        time.setTo(Instant.parse("2028-02-29T03:00:00Z"));
        host = new App();
        expectOk(login(host, EMAIL, PASSWORD));

        expectCreated(at(single, "2029-02-28T12:00:00+09:00"));
        expectInvalid(at(single, "2029-02-28T12:01:00+09:00"), "sessions[0].startAt");
    }

    @Test
    void 회차는_시간_순서이고_겹치지_않는다() throws Exception {
        expectInvalid(createSchedule(host, course, scheduleForm(days(2), days(1))), "sessions[1].startAt");
        expectInvalid(createSchedule(host, course, scheduleForm(days(1), days(1))), "sessions[1].startAt");
        expectInvalid(createSchedule(host, course,
                scheduleForm(days(1), days(2), days(2).plusMinutes(149))), "sessions[2].startAt");
        // 끝과 시작이 같은 것은 겹침이 아님
        expectCreated(createSchedule(host, course, scheduleForm(days(1), days(1).plusMinutes(150))));
    }

    @Test
    void 다른_일정과는_겹쳐도_된다() throws Exception {
        expectCreated(createSchedule(host, single, scheduleForm(days(1))));
        expectCreated(createSchedule(host, single, scheduleForm(days(1))));
    }

    @Test
    void 분_단위까지만_받는다() throws Exception {
        expectInvalid(at(single, "2027-01-13T19:00:01+09:00"), "sessions[0].startAt");
        expectInvalid(at(single, "2027-01-13T19:00:00.001+09:00"), "sessions[0].startAt");
        expectCreated(at(single, "2027-01-13T10:00:00Z"));
    }

    @Test
    void 저장할_수_없는_먼_일시와_비어_있는_일시를_거절한다() throws Exception {
        expectInvalid(at(course, "2027-01-13T19:00:00+09:00", "+999999999-01-01T00:00:00Z"), "sessions[1].startAt");
        expectInvalid(host.post(schedulesOf(single), "{\"sessions\":[{}],\"capacity\":1}"), "sessions[0].startAt");
        expectError(at(single, "내일"), 400, "BAD_REQUEST");
        expectInvalid(host.post(schedulesOf(single), "{\"capacity\":1}"), "sessions");
    }

    private String messageOf(HttpResponse<String> response) {
        return expectError(response, 400, "VALIDATION_FAILED").get("fieldErrors").get(0).get("message").asString();
    }

    private static Duration days(int days) {
        return Duration.ofDays(days);
    }

    private Map<String, Object> daily(int count) {
        return scheduleForm(IntStream.rangeClosed(1, count).mapToObj(Duration::ofDays).toArray(Duration[]::new));
    }

    private HttpResponse<String> at(long program, String... startAts) throws Exception {
        return createSchedule(host, program, Map.of("capacity", 10,
                "sessions", List.of(startAts).stream().map(startAt -> Map.of("startAt", startAt)).toList()));
    }
}
