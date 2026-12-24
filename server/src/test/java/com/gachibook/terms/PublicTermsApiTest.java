package com.gachibook.terms;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PublicTermsApiTest extends TermsTestBase {

    @ParameterizedTest
    @ValueSource(strings = {SERVICE, CONSENT, POLICY})
    void 로그인_없이_현재와_시행_예정_버전이_보인다(String type) throws Exception {
        insert(type, 2, TODAY.minusDays(1));
        insert(type, 3, TODAY.plusDays(1));

        HttpResponse<String> response = get("/api/terms/" + type);
        var data = expectOk(response);
        assertThat(data.propertyNames()).containsExactlyInAnyOrder("type", "current", "upcoming");
        assertThat(data.get("type").asString()).isEqualTo(type);
        assertThat(data.get("current").propertyNames())
                .containsExactlyInAnyOrder("id", "versionNo", "effectiveDate", "body");
        assertThat(data.get("current").get("versionNo").asInt()).isEqualTo(2);
        assertThat(data.get("current").get("body").asString()).isEqualTo(type + " v2");
        assertThat(data.get("upcoming").get("versionNo").asInt()).isEqualTo(3);
        assertThat(data.get("upcoming").get("effectiveDate").asString()).isEqualTo("2027-03-11");
        // 003 SC-001: 다음 조회 때 바로 반영
        assertThat(response.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
    }

    @Test
    void 시행_예정이_없으면_null이다() throws Exception {
        var data = expectOk(get("/api/terms/" + SERVICE));

        assertThat(data.get("current").get("versionNo").asInt()).isEqualTo(1);
        assertThat(data.get("upcoming").isNull()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"NOTICE", "terms_of_service", "1"})
    void 없는_종류는_404다(String type) throws Exception {
        expectError(get("/api/terms/" + type), 404, "NOT_FOUND");
    }

    // 003 research R3
    @Test
    void 빈_DB에_세_약관의_첫_버전이_초안으로_들어간다() {
        Flyway flyway = Flyway.configure().dataSource(dataSource).schemas("terms_seed_check")
                .locations("classpath:db/migration").cleanDisabled(false).load();
        flyway.clean();
        flyway.migrate();

        assertThat(jdbc.queryForList("""
                select type || ' ' || version_no || ' ' || effective_date || ' '
                       || (created_at at time zone 'Asia/Seoul')::date
                from terms_seed_check.terms_version order by id""", String.class))
                .containsExactly("TERMS_OF_SERVICE 1 2026-12-24 2026-12-17",
                        "PRIVACY_CONSENT 1 2026-12-24 2026-12-17", "PRIVACY_POLICY 1 2026-12-24 2026-12-17");
        assertThat(jdbc.queryForList("select body from terms_seed_check.terms_version", String.class))
                .allSatisfy(body -> assertThat(body.lines().findFirst().orElse("")).contains("초안"));
        flyway.clean();
    }
}
