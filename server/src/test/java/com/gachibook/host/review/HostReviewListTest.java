package com.gachibook.host.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.HostApiTestBase;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

class HostReviewListTest extends HostApiTestBase {

    private Staff staff;

    @BeforeEach
    void data() throws Exception {
        // 만든 순서와 요청 시각의 순서를 다르게 함
        insert("c@example.com", "Clay CAFÉ", null, "PENDING", LocalDateTime.of(2027, 1, 3, 0, 0));
        insert("a@example.com", "흙과 손", null, "PENDING", LocalDateTime.of(2027, 1, 1, 0, 0));
        insert("b@example.com", "새 이름", "옛 이름", "PENDING", LocalDateTime.of(2027, 1, 2, 23, 59, 59));
        insert("d@example.com", "반려된 손", null, "REJECTED", LocalDateTime.of(2027, 1, 2, 0, 0));
        insert("e@example.com", "승인된 손", null, "APPROVED", LocalDateTime.of(2027, 1, 4, 0, 0));
        staff = staff(Role.SUPER_ADMIN);
    }

    @Test
    void 처음에는_심사_중만_오래된_순이다() throws Exception {
        JsonNode list = list("");

        assertThat(names(list)).containsExactly("흙과 손", "새 이름", "Clay CAFÉ");
        assertThat(list.get("totalElements").asInt()).isEqualTo(3);
        JsonNode change = list.get("items").get(1);
        assertThat(change.propertyNames()).containsExactlyInAnyOrder("id", "type", "activityName",
                "previousActivityName", "memberName", "requestedAt", "status");
        assertThat(change.get("type").asString()).isEqualTo("NAME_CHANGE");
        assertThat(change.get("previousActivityName").asString()).isEqualTo("옛 이름");
        assertThat(change.get("memberName").asString()).isEqualTo("김가치");
        assertThat(change.get("requestedAt").asString()).isEqualTo("2027-01-02T23:59:59+09:00");
        assertThat(change.get("status").asString()).isEqualTo("PENDING");
        assertThat(list.get("items").get(0).get("previousActivityName").isNull()).isTrue();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "status=ALL                                           | 흙과 손,반려된 손,새 이름,Clay CAFÉ,승인된 손",
            "status=ALL&sort=requestedAt,desc                     | 승인된 손,Clay CAFÉ,새 이름,반려된 손,흙과 손",
            "status=REJECTED                                      | 반려된 손",
            "status=APPROVED                                      | 승인된 손",
            "type=NAME_CHANGE                                     | 새 이름",
            "type=ONBOARDING                                      | 흙과 손,Clay CAFÉ",
            "activityName=흙과손                                  | 흙과 손",
            "activityName=과%20%20손                              | 흙과 손",
            "activityName=옛이름                                  | 새 이름",
            "activityName=이름                                    | 새 이름",
            "activityName=CLAY                                    | Clay CAFÉ",
            "activityName=yCafé                                   | Clay CAFÉ",
            "activityName=%20                                     | 흙과 손,새 이름,Clay CAFÉ",
            "activityName=%25                                     | ''",
            "activityName=_                                       | ''",
            "activityName=손&status=ALL                           | 흙과 손,반려된 손,승인된 손",
            "requestedFrom=2027-01-02&requestedTo=2027-01-02      | 새 이름",
            "requestedFrom=2027-01-03                             | Clay CAFÉ",
            "requestedTo=2027-01-01                               | 흙과 손",
            "requestedFrom=2027-01-04                             | ''"})
    void 조건에_맞는_요청만_보인다(String query, String expected) throws Exception {
        assertThat(names(list("?" + encode(query))))
                .containsExactlyElementsOf(expected.isEmpty() ? List.of() : List.of(expected.split(",")));
    }

    @Test
    void 요청_시각이_같으면_먼저_만든_순서로_쪽을_나눈다() throws Exception {
        for (int i = 10; i < 20; i++) {
            insert("p" + i + "@example.com", "공방" + i, null, "PENDING", LocalDateTime.of(2027, 1, 5, 0, 0));
        }

        JsonNode second = list("?page=2");

        assertThat(names(second)).containsExactly("공방17", "공방18", "공방19");
        assertThat(second.get("totalElements").asInt()).isEqualTo(13);
        assertThat(second.get("totalPages").asInt()).isEqualTo(2);
    }

    @ParameterizedTest
    @CsvSource({"sort=activityName, VALIDATION_FAILED", "size=30, VALIDATION_FAILED", "status=NONE, BAD_REQUEST",
            "requestedFrom=2027.1.2, BAD_REQUEST"})
    void 쓸_수_없는_조건은_거절한다(String query, String code) throws Exception {
        expectError(staff.get(REVIEWS + "?" + query), 400, code);
    }

    @Test
    void 대기_건수는_두_종류를_더하고_처리한_만큼_준다() throws Exception {
        assertThat(pendingCount()).isEqualTo(3);

        long review = jdbc.sql("select id from host_review where activity_name = '흙과 손'").query(Long.class).single();
        expectNull(reject(staff, review, 0, "사유"));

        assertThat(pendingCount()).isEqualTo(2);
        assertThat(names(list(""))).containsExactly("새 이름", "Clay CAFÉ");
    }

    // 004 research R8: 예약 작업이 지우기 전이어도 없는 회원
    @Test
    void 삭제_예정_시각이_지난_회원의_요청은_보이지_않는다() throws Exception {
        String email = "d@example.com";
        long review = jdbc.sql("select id from host_review where member_id = ?").param(memberId(email))
                .query(Long.class).single();
        App app = new App();
        expectOk(login(app, email, PASSWORD));
        expectOk(withdraw(app));
        assertThat(names(list("?status=REJECTED"))).containsExactly("반려된 손");

        time.advance(Duration.ofDays(7));
        staff = staff(Role.OPERATIONS);

        assertThat(names(list("?status=REJECTED"))).isEmpty();
        expectError(staff.get(REVIEWS + "/" + review), 404, "NOT_FOUND");
    }

    private int pendingCount() throws Exception {
        return expectOk(staff.get(REVIEWS + "/pending-count")).get("count").asInt();
    }

    private JsonNode list(String query) throws Exception {
        return expectOk(staff.get(REVIEWS + query));
    }

    private static List<String> names(JsonNode list) {
        return list.get("items").valueStream().map(item -> item.get("activityName").asString()).toList();
    }

    // 이전 이름이 있으면 활동명 변경 요청
    private void insert(String email, String name, String previous, String status, LocalDateTime requestedAt) {
        long operator = staff(Role.OPERATIONS).id();
        boolean change = previous != null;
        boolean pending = status.equals("PENDING");
        jdbc.sql("""
                insert into host_review (member_id, type, kind, activity_name, intro, phone, previous_activity_name,
                    status, requested_at, reject_reason, reviewed_by, reviewed_at, version, created_at, updated_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?::timestamp at time zone 'Asia/Seoul', ?, ?,
                    case when ? then null else now() end, 0, now(), now())""")
                .params(java.util.Arrays.asList(newMember(email).getId(), change ? "NAME_CHANGE" : "ONBOARDING",
                        change ? null : "INDIVIDUAL", name, change ? null : "소개", change ? null : "021234567",
                        previous, status, requestedAt.toString(), status.equals("REJECTED") ? "사유" : null,
                        pending ? null : operator, pending)).update();
    }

    // 한글처럼 ASCII가 아닌 글자만 인코딩하고 나머지는 적은 그대로 보냄
    private static String encode(String query) {
        StringBuilder encoded = new StringBuilder();
        query.chars().forEach(c -> encoded.append(c < 128 ? String.valueOf((char) c)
                : URLEncoder.encode(String.valueOf((char) c), StandardCharsets.UTF_8)));
        return encoded.toString();
    }
}
