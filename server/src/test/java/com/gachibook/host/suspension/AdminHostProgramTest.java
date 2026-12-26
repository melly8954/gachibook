package com.gachibook.host.suspension;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.ProgramApiTestBase;
import jakarta.persistence.EntityManagerFactory;
import java.time.Duration;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 운영자가 보는 호스트의 프로그램 (006 research R13, program-api 4장) */
class AdminHostProgramTest extends ProgramApiTestBase {

    @Autowired
    EntityManagerFactory entityManagers;

    private Staff staff;
    private App host;
    private long memberId;

    @BeforeEach
    void login() throws Exception {
        staff = staff(Role.OPERATIONS);
        host = host();
        memberId = memberId(EMAIL);
    }

    @Test
    void 목록과_상세에_공개_프로그램_수가_보인다() throws Exception {
        published(host, fullForm());
        published(host, fullForm());
        created(host, titleOnly());
        expectOk(unpublish(host, published(host, fullForm())));
        approvedHost("b@example.com", "나무와손");

        JsonNode items = expectOk(staff.get(HOSTS)).get("items");

        assertThat(items.valueStream().map(item ->
                item.get("activityName").asString() + " " + item.get("publicProgramCount").asLong()))
                .containsExactly("나무와손 0", "흙과손 2");
        assertThat(expectOk(staff.get(HOSTS + "/" + memberId)).get("publicProgramCount").asLong()).isEqualTo(2);
    }

    @Test
    void 프로그램은_등록일_최신순이고_삭제된_것은_빠진다() throws Exception {
        long draft = created(host, titleOnly());
        time.advance(Duration.ofSeconds(1));
        long hidden = published(host, fullForm());
        hideByOperator(hidden, "사유");
        time.advance(Duration.ofSeconds(1));
        long deleted = published(host, fullForm());
        expectOk(unpublish(host, deleted));
        expectNull(delete(host, deleted));
        time.advance(Duration.ofSeconds(1));
        long shown = published(host, fullForm());
        App other = approvedHost("b@example.com", "나무와손");
        created(other, titleOnly());
        // 고친 순서가 아니라 등록한 순서
        expectOk(update(host, draft, with(titleOnly(), "title", "고친 제목")));

        JsonNode page = expectOk(staff.get(programsOf(memberId)));

        assertThat(page.get("items").valueStream().map(row ->
                row.get("id").asLong() + " " + row.get("status").asString()))
                .containsExactly(shown + " PUBLIC", hidden + " OPERATOR_HIDDEN", draft + " DRAFT");
        assertThat(page.get("totalElements").asInt()).isEqualTo(3);
        assertThat(page.at("/items/0").propertyNames())
                .containsExactlyInAnyOrder("id", "title", "status", "createdAt");
        assertThat(page.at("/items/2/title").asString()).isEqualTo("고친 제목");
        assertThat(errorFields(expectError(staff.get(programsOf(memberId) + "?page=0&size=7"), 400,
                "VALIDATION_FAILED"))).containsExactlyInAnyOrder("page", "size");
    }

    @Test
    void 호스트가_아니면_404이고_권한이_없으면_거절한다() throws Exception {
        expectError(staff.get(programsOf(0)), 404, "NOT_FOUND");
        expectError(staff.get(programsOf(newMember("b@example.com").getId())), 404, "NOT_FOUND");
        expectError(staff(Role.CONTENT).get(programsOf(memberId)), 403, "FORBIDDEN");
        expectError(host.get(programsOf(memberId)), 401, "UNAUTHENTICATED");
        assertThat(expectOk(staff.get(programsOf(memberId))).get("items")).isEmpty();
    }

    // 004 research R8: 예약 작업이 지우기 전이어도 없는 회원
    @Test
    void 삭제_예정_시각이_지난_호스트의_프로그램은_보이지_않는다() throws Exception {
        created(host, titleOnly());
        expectOk(withdraw(host));
        assertThat(expectOk(staff.get(programsOf(memberId))).get("items")).hasSize(1);

        time.advance(Duration.ofDays(7));

        expectError(staff(Role.OPERATIONS).get(programsOf(memberId)), 404, "NOT_FOUND");
    }

    @Test
    void 호스트가_늘어도_질의_수가_같다() throws Exception {
        published(host, fullForm());
        // 처음 부를 때만 하는 조회를 뺌
        statementsOfList();
        long one = statementsOfList();
        for (String name : List.of("나무", "유리", "가죽")) {
            approvedHost(name.hashCode() + "@example.com", name + "공방");
        }

        assertThat(statementsOfList()).isEqualTo(one);
    }

    private long statementsOfList() throws Exception {
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            expectOk(staff.get(HOSTS));
            return statistics.getPrepareStatementCount();
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    private static String programsOf(long memberId) {
        return HOSTS + "/" + memberId + "/programs";
    }
}
