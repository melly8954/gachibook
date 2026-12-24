package com.gachibook.terms;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class TermsStatusTest extends TermsTestBase {

    private static final LocalDate EFFECTIVE = LocalDate.of(2027, 3, 20);

    // 003 FR-002 수용 시나리오 3: 시행일 0시(KST)에 바뀜
    @Test
    void 시행일_0시에_새_버전이_현재가_된다() throws Exception {
        long v2 = insert(SERVICE, 2, EFFECTIVE);

        clock.setTo(EFFECTIVE.minusDays(1).atTime(23, 59, 59));
        var before = expectOk(get("/api/terms/" + SERVICE));
        assertThat(before.get("current").get("id").asLong()).isEqualTo(serviceV1);
        assertThat(before.get("upcoming").get("id").asLong()).isEqualTo(v2);
        assertThat(statuses(SERVICE)).containsExactly("2 UPCOMING", "1 CURRENT");
        assertThat(detail(v2).get("status").asString()).isEqualTo("UPCOMING");

        clock.setTo(EFFECTIVE.atStartOfDay());
        var after = expectOk(get("/api/terms/" + SERVICE));
        assertThat(after.get("current").get("id").asLong()).isEqualTo(v2);
        assertThat(after.get("upcoming").isNull()).isTrue();
        assertThat(statuses(SERVICE)).containsExactly("2 CURRENT", "1 PREVIOUS");
        assertThat(detail(v2).get("status").asString()).isEqualTo("CURRENT");
        assertThat(detail(serviceV1).get("status").asString()).isEqualTo("PREVIOUS");
    }

    @Test
    void 다른_종류의_버전은_영향을_주지_않는다() throws Exception {
        insert(SERVICE, 2, LocalDate.of(2027, 2, 1));
        insert(SERVICE, 3, EFFECTIVE);

        assertThat(statuses(SERVICE)).containsExactly("3 UPCOMING", "2 CURRENT", "1 PREVIOUS");
        assertThat(statuses(POLICY)).containsExactly("1 CURRENT");
        assertThat(expectOk(get("/api/terms/" + POLICY)).get("upcoming").isNull()).isTrue();
    }
}
