package com.gachibook.host.suspension;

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

/** 운영자의 호스트 목록과 상세 (005 A-06, A-07, 011 FR-004) */
class AdminHostApiTest extends HostApiTestBase {

    private Staff staff;

    @BeforeEach
    void login() {
        staff = staff(Role.SUPER_ADMIN);
    }

    private void hosts() {
        insert("c@example.com", "박하늘", "Clay CAFÉ", "0311234567", "ACTIVE", LocalDateTime.of(2027, 1, 3, 0, 0));
        insert("b@example.com", "이바다", "흙과 손", "01012345678", "SUSPENDED", LocalDateTime.of(2027, 1, 1, 0, 0));
        insert("a@example.com", "박바다", "나무", "021234567", "ACTIVE", LocalDateTime.of(2027, 1, 2, 23, 59, 59));
        insert("d@example.com", "최구름", "도자기 손", "07012345678", "RESIGNED", LocalDateTime.of(2027, 1, 4, 0, 0));
    }

    @Test
    void 활동명_가나다순이고_연락처는_가려져_있다() throws Exception {
        hosts();

        JsonNode list = list("");

        assertThat(names(list)).containsExactly("Clay CAFÉ", "나무", "도자기 손", "흙과 손");
        assertThat(list.get("items").valueStream().map(item -> item.get("maskedPhone").asString()))
                .containsExactly("031-****-4567", "02-****-4567", "070-****-5678", "010-****-5678");
        JsonNode item = list.at("/items/1");
        assertThat(item.propertyNames()).containsExactlyInAnyOrder("memberId", "activityName", "memberName",
                "maskedPhone", "status", "approvedAt", "publicProgramCount");
        assertThat(item.get("memberId").asLong()).isEqualTo(memberId("a@example.com"));
        assertThat(item.get("memberName").asString()).isEqualTo("박바다");
        assertThat(item.get("status").asString()).isEqualTo("ACTIVE");
        assertThat(item.get("approvedAt").asString()).isEqualTo("2027-01-02T23:59:59+09:00");
        assertThat(list.toString()).doesNotContain("01012345678", "021234567");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "status=ACTIVE                                   | Clay CAFÉ,나무",
            "status=SUSPENDED                                | 흙과 손",
            "status=RESIGNED                                 | 도자기 손",
            "activityName=과손                               | 흙과 손",
            "activityName=cLaY                               | Clay CAFÉ",
            "activityName=손&status=RESIGNED                 | 도자기 손",
            "memberName=바다                                 | 나무,흙과 손",
            "memberName=%20박                                | Clay CAFÉ,나무",
            "memberName=%25                                  | ''",
            "memberName=박&activityName=나                   | 나무",
            "approvedFrom=2027-01-02&approvedTo=2027-01-02   | 나무",
            "approvedFrom=2027-01-03                         | Clay CAFÉ,도자기 손",
            "approvedTo=2027-01-01                           | 흙과 손",
            "sort=approvedAt,desc                            | 도자기 손,Clay CAFÉ,나무,흙과 손",
            "sort=approvedAt,asc                             | 흙과 손,나무,Clay CAFÉ,도자기 손",
            "sort=activityName,desc                          | 흙과 손,도자기 손,나무,Clay CAFÉ"})
    void 조건에_맞는_호스트만_보인다(String query, String expected) throws Exception {
        hosts();

        JsonNode list = list("?" + encode(query));

        List<String> names = expected.isEmpty() ? List.of() : List.of(expected.split(","));
        assertThat(names(list)).containsExactlyElementsOf(names);
        assertThat(list.get("totalElements").asInt()).isEqualTo(names.size());
    }

    @ParameterizedTest
    @CsvSource({"sort=memberName, VALIDATION_FAILED", "status=NONE, BAD_REQUEST"})
    void 쓸_수_없는_조건은_거절한다(String query, String code) throws Exception {
        expectError(staff.get(HOSTS + "?" + query), 400, code);
    }

    @Test
    void 상세에_원본_연락처와_사진과_이력이_보인다() throws Exception {
        App host = approvedHost(EMAIL, "첫이름");
        long id = memberId(EMAIL);
        long image = uploaded(host, "PROFILE");
        setProfileImage(host, image);
        time.advance(Duration.ofMinutes(1));
        approved(nameRequested(host, "둘째이름"));
        rejected(nameRequested(host, "반려된이름"), "사유");
        expectNull(suspend(staff, id, "문의에 답하지 않음"));
        time.advance(Duration.ofMinutes(1));
        expectNull(release(staff, id));
        expectNull(resign(host));
        time.advance(Duration.ofMinutes(1));
        approved(applied(host, "셋째이름"));

        JsonNode detail = expectOk(staff.get(HOSTS + "/" + id));

        assertThat(detail.propertyNames()).containsExactlyInAnyOrder("memberId", "memberName", "status", "approvedAt",
                "kind", "activityName", "intro", "phone", "businessName", "businessNumber", "profileImage",
                "suspensions", "nameHistory", "publicProgramCount");
        assertThat(detail.get("memberId").asLong()).isEqualTo(id);
        assertThat(detail.get("memberName").asString()).isEqualTo("김가치");
        assertThat(detail.get("activityName").asString()).isEqualTo("셋째이름");
        assertThat(detail.get("phone").asString()).isEqualTo("021234567");
        assertThat(detail.get("businessName").asString()).isEqualTo("흙과손 공방");
        assertThat(detail.at("/profileImage/imageId").asLong()).isEqualTo(image);
        assertThat(detail.at("/profileImage/url").asString()).endsWith("-800.jpg");
        assertThat(detail.get("suspensions").valueStream().map(row -> row.get("action").asString()))
                .containsExactly("RELEASED", "SUSPENDED");
        assertThat(detail.at("/suspensions/1").propertyNames())
                .containsExactlyInAnyOrder("action", "reason", "operatorName", "createdAt");
        assertThat(detail.at("/suspensions/1/reason").asString()).isEqualTo("문의에 답하지 않음");
        assertThat(detail.get("nameHistory").valueStream().map(row ->
                row.get("previousActivityName").asString() + ">" + row.get("activityName").asString()))
                .containsExactly("둘째이름>셋째이름", "첫이름>둘째이름");
    }

    @Test
    void 호스트가_아닌_회원은_404다() throws Exception {
        expectError(staff.get(HOSTS + "/" + newMember(EMAIL).getId()), 404, "NOT_FOUND");
    }

    // 004 research R8: 예약 작업이 지우기 전이어도 없는 회원
    @Test
    void 삭제_예정_시각이_지난_회원의_호스트는_보이지_않는다() throws Exception {
        App host = approvedHost(EMAIL, "흙과손");
        long id = memberId(EMAIL);
        expectOk(withdraw(host));
        assertThat(names(list(""))).containsExactly("흙과손");

        time.advance(Duration.ofDays(7));
        staff = staff(Role.OPERATIONS);

        assertThat(names(list(""))).isEmpty();
        expectError(staff.get(HOSTS + "/" + id), 404, "NOT_FOUND");
        expectError(suspend(staff, id, "사유"), 404, "NOT_FOUND");
    }

    private JsonNode list(String query) throws Exception {
        return expectOk(staff.get(HOSTS + query));
    }

    private static List<String> names(JsonNode list) {
        return list.get("items").valueStream().map(item -> item.get("activityName").asString()).toList();
    }

    private void insert(String email, String memberName, String name, String phone, String status,
            LocalDateTime approvedAt) {
        long id = newMember(email).getId();
        jdbc.sql("update member set name = ? where id = ?").param(memberName).param(id).update();
        jdbc.sql("""
                insert into host (member_id, kind, activity_name, intro, phone, status, approved_at, version,
                                  created_at, updated_at)
                values (?, 'INDIVIDUAL', ?, '소개', ?, ?, ?::timestamp at time zone 'Asia/Seoul', 0, now(), now())""")
                .params(id, name, phone, status, approvedAt.toString()).update();
    }

    // 한글처럼 ASCII가 아닌 글자만 인코딩하고 나머지는 적은 그대로 보냄
    private static String encode(String query) {
        StringBuilder encoded = new StringBuilder();
        query.chars().forEach(c -> encoded.append(c < 128 ? String.valueOf((char) c)
                : URLEncoder.encode(String.valueOf((char) c), StandardCharsets.UTF_8)));
        return encoded.toString();
    }
}
