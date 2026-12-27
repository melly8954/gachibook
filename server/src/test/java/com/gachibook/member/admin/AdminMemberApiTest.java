package com.gachibook.member.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.support.BookingApiTestBase;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/** 운영자의 회원 조회 (011 FR-003, FR-004, A-08, A-09, SC-001) */
class AdminMemberApiTest extends BookingApiTestBase {

    private static final String MEMBERS = "/api/admin/members";
    private static final int EXTRA_VERSION = 99;

    private Staff staff;

    @BeforeEach
    void login() {
        staff = staff(Role.OPERATIONS);
    }

    @AfterEach
    void removeTerms() {
        jdbc.sql("delete from terms_consent").update();
        jdbc.sql("delete from terms_version where version_no = ?").param(EXTRA_VERSION).update();
    }

    private void people() {
        member("ho@example.com", "박하늘", "01012345678", "2027-01-03T00:00:00+09:00");
        member("a@example.com", "이바다", "0111234567", "2027-01-01T00:00:00+09:00");
        member("hong@example.com", "김바다", "01098765432", "2027-01-02T23:59:59+09:00");
        member("choi@test.com", "최구름", "01055556666", "2027-01-04T00:00:00+09:00");
        host("ho@example.com", "ACTIVE");
        host("a@example.com", "SUSPENDED");
        host("choi@test.com", "RESIGNED");
        withdrawing("hong@example.com", "2027-01-08T00:00:00+09:00");
    }

    @Test
    void 이름순이고_이메일과_연락처는_가려져_있다() throws Exception {
        people();

        JsonNode list = list("");

        assertThat(list.get("items").valueStream().map(row -> row.get("name").asString() + " "
                + row.get("maskedEmail").asString() + " " + row.get("maskedPhone").asString() + " "
                + row.get("host").asBoolean() + " " + row.get("status").asString()))
                .containsExactly("김바다 ho***@example.com 010-****-5432 false WITHDRAWING",
                        "박하늘 h***@example.com 010-****-5678 true ACTIVE",
                        "이바다 a***@example.com 011-****-4567 true ACTIVE",
                        "최구름 ch***@test.com 010-****-6666 false ACTIVE");
        JsonNode first = list.at("/items/0");
        assertThat(first.propertyNames()).containsExactlyInAnyOrder("memberId", "name", "maskedEmail", "maskedPhone",
                "joinedAt", "host", "status", "deletionScheduledAt");
        assertThat(first.get("memberId").asLong()).isEqualTo(memberId("hong@example.com"));
        assertThat(first.get("joinedAt").asString()).isEqualTo("2027-01-02T23:59:59+09:00");
        assertThat(first.get("deletionScheduledAt").asString()).isEqualTo("2027-01-08T00:00:00+09:00");
        assertThat(list.at("/items/1/deletionScheduledAt").isNull()).isTrue();
        assertThat(list.toString()).doesNotContain("ho@example.com", "a@example.com", "hong@", "choi@", "01012345678",
                "0111234567", "01098765432", "01055556666");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "name=바다                                   | 김바다,이바다",
            "name=%20박                                  | 박하늘",
            "name=%25                                    | ''",
            "email=HONG                                  | 김바다",
            "email=ong@ex                                | 김바다",
            "email=example.com&name=이                   | 이바다",
            "host=true                                   | 박하늘,이바다",
            "host=false                                  | 김바다,최구름",
            "status=ACTIVE                               | 박하늘,이바다,최구름",
            "status=WITHDRAWING                          | 김바다",
            "joinedFrom=2027-01-02&joinedTo=2027-01-02   | 김바다",
            "joinedFrom=2027-01-03                       | 박하늘,최구름",
            "joinedTo=2027-01-01                         | 이바다",
            "sort=name,desc                              | 최구름,이바다,박하늘,김바다"})
    void 조건에_맞는_회원만_보인다(String query, String expected) throws Exception {
        people();

        JsonNode list = list("?" + encoded(query));

        List<String> names = expected.isEmpty() ? List.of() : List.of(expected.split(","));
        assertThat(names(list)).containsExactlyElementsOf(names);
        assertThat(list.get("totalElements").asInt()).isEqualTo(names.size());
    }

    @ParameterizedTest
    @CsvSource({"sort=email, VALIDATION_FAILED", "size=7, VALIDATION_FAILED", "status=DELETED, BAD_REQUEST"})
    void 쓸_수_없는_조건은_거절한다(String query, String code) throws Exception {
        expectError(staff.get(MEMBERS + "?" + query), 400, code);
    }

    // 004 research R8: 예약 작업이 지우기 전이어도 없는 회원
    @Test
    void 탈퇴는_유예_중인_회원만_보인다() throws Exception {
        long waiting = withdrawnMember("b@example.com").getId();
        JsonNode detail = member(waiting);
        assertThat(detail.get("status").asString()).isEqualTo("WITHDRAWING");
        assertThat(detail.get("withdrawnAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
        assertThat(detail.get("deletionScheduledAt").asString()).isEqualTo("2027-01-12T12:00:00+09:00");

        time.advance(Duration.ofDays(7));
        staff = staff(Role.OPERATIONS);
        long erased = newMember("c@example.com").getId();
        erase(erased);

        assertThat(names(list(""))).isEmpty();
        for (long id : new long[] {waiting, erased, 0}) {
            expectError(staff.get(MEMBERS + "/" + id), 404, "NOT_FOUND");
            expectError(staff.get(MEMBERS + "/" + id + "/bookings"), 404, "NOT_FOUND");
        }
    }

    @Test
    void 상세에는_원본과_동의한_약관이_보인다() throws Exception {
        long id = newMember(EMAIL).getId();
        long later = jdbc.sql("""
                insert into terms_version (type, version_no, body, effective_date, version, created_at, updated_at)
                values ('TERMS_OF_SERVICE', ?, '본문', '2099-01-01', 0, '2026-01-01', '2026-01-01') returning id""")
                .param(EXTRA_VERSION).query(Long.class).single();
        consent(id, currentTerms("TERMS_OF_SERVICE"), "2027-01-01T10:00:00+09:00");
        consent(id, later, "2027-01-02T10:00:00+09:00");

        JsonNode detail = member(id);

        assertThat(detail.propertyNames()).containsExactlyInAnyOrder("memberId", "name", "email", "phone", "joinedAt",
                "status", "withdrawnAt", "deletionScheduledAt", "hostState", "hostRecorded", "consents");
        assertThat(detail.get("email").asString()).isEqualTo(EMAIL);
        assertThat(detail.get("phone").asString()).isEqualTo("01012345678");
        assertThat(detail.get("withdrawnAt").isNull()).isTrue();
        assertThat(detail.get("consents").valueStream().map(row -> row.get("type").asString() + " "
                + row.get("versionNo").asInt() + " " + row.get("consentedAt").asString()))
                .containsExactly("TERMS_OF_SERVICE 99 2027-01-02T10:00:00+09:00",
                        "TERMS_OF_SERVICE 1 2027-01-01T10:00:00+09:00");
    }

    @Test
    void 입점_상태가_보인다() throws Exception {
        App app = loggedIn(EMAIL);
        expectHost("NONE", false);
        long review = applied(app, "흙과손");
        expectHost("PENDING", false);
        rejected(review, "사유");
        expectHost("REJECTED", false);
        approved(applied(app, "흙과손"));
        expectHost("APPROVED", true);
        suspended(EMAIL);
        expectHost("SUSPENDED", true);
        setHostStatus(EMAIL, "RESIGNED");
        expectHost("RESIGNED", true);
    }

    @Test
    void 예약_이력은_신청_최신순이다() throws Exception {
        App host = host();
        newMember(GUEST);
        newMember("b@example.com");
        long program = published(host, singleForm(ConfirmMode.AUTO));
        ProgramSchedule schedule = newSchedule(program, DAY.multipliedBy(5), DAY.multipliedBy(6));
        long first = confirmedBooking(GUEST, schedule, 2);
        time.advance(Duration.ofMinutes(1));
        long second = confirmedBooking(GUEST, newSchedule(program, DAY.multipliedBy(3)), 1);
        confirmedBooking("b@example.com", schedule, 1);

        JsonNode page = expectOk(staff.get(MEMBERS + "/" + memberId(GUEST) + "/bookings"));

        assertThat(page.get("items").valueStream().map(row -> row.get("id").asLong())).containsExactly(second, first);
        assertThat(page.get("totalElements").asInt()).isEqualTo(2);
        JsonNode row = page.at("/items/1");
        assertThat(row.propertyNames()).containsExactlyInAnyOrder("id", "bookingNumber", "programTitle",
                "programDeleted", "firstSessionStartAt", "sessionCount", "people", "status", "requestedAt");
        assertThat(row.get("sessionCount").asInt()).isEqualTo(2);
        assertThat(row.get("people").asInt()).isEqualTo(2);
        assertThat(row.get("status").asString()).isEqualTo("CONFIRMED");
        assertThat(row.get("requestedAt").asString()).isEqualTo("2027-01-05T12:00:00+09:00");
    }

    private void expectHost(String state, boolean recorded) throws Exception {
        JsonNode detail = member(memberId(EMAIL));
        assertThat(detail.get("hostState").asString()).isEqualTo(state);
        assertThat(detail.get("hostRecorded").asBoolean()).isEqualTo(recorded);
    }

    private JsonNode member(long id) throws Exception {
        return expectOk(staff.get(MEMBERS + "/" + id));
    }

    private JsonNode list(String query) throws Exception {
        return expectOk(staff.get(MEMBERS + query));
    }

    private static List<String> names(JsonNode list) {
        return list.get("items").valueStream().map(row -> row.get("name").asString()).toList();
    }

    private void member(String email, String name, String phone, String joinedAt) {
        jdbc.sql("update member set name = ?, phone = ?, created_at = ?::timestamptz where id = ?")
                .params(name, phone, joinedAt, newMember(email).getId()).update();
    }

    private void host(String email, String status) {
        jdbc.sql("""
                insert into host (member_id, kind, activity_name, intro, phone, status, approved_at, version,
                                  created_at, updated_at)
                values (?, 'INDIVIDUAL', '활동명', '소개', '021234567', ?, now(), 0, now(), now())""")
                .params(memberId(email), status).update();
    }

    private void withdrawing(String email, String deletionScheduledAt) {
        jdbc.sql("""
                update member set status = 'WITHDRAWING', withdrawn_at = now(), deletion_scheduled_at = ?::timestamptz
                 where id = ?""").params(deletionScheduledAt, memberId(email)).update();
    }

    private void consent(long memberId, long termsId, String at) {
        jdbc.sql("insert into terms_consent (member_id, terms_version_id, created_at) values (?, ?, ?::timestamptz)")
                .params(memberId, termsId, at).update();
    }

    // 한글처럼 ASCII가 아닌 글자만 인코딩하고 나머지는 적은 그대로 보냄
    private static String encoded(String query) {
        StringBuilder encoded = new StringBuilder();
        query.chars().forEach(c -> encoded.append(c < 128 ? String.valueOf((char) c)
                : URLEncoder.encode(String.valueOf((char) c), StandardCharsets.UTF_8)));
        return encoded.toString();
    }
}
