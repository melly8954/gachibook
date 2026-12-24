package com.gachibook.category;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ApiTestBase;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** 운영 마이그레이션이 넣는 처음 데이터 (003 FR-003, research R3) */
class ReferenceDataSeedTest extends ApiTestBase {

    // 다른 테스트가 바꾼 데이터에 영향받지 않게 따로 만드는 스키마
    private static final String SCHEMA = "seed_check";

    @Autowired
    DataSource dataSource;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void 빈_DB에_카테고리와_가격_구간이_들어간다() {
        Flyway flyway = Flyway.configure().dataSource(dataSource).schemas(SCHEMA)
                .locations("classpath:db/migration").cleanDisabled(false).load();
        flyway.clean();
        flyway.migrate();

        assertThat(jdbc.queryForList(
                "select name || ' ' || icon || ' ' || hidden from seed_check.category order by display_order", String.class))
                .containsExactly("공예 AMPHORA false", "요리 CHEF_HAT false", "베이킹 CROISSANT false",
                        "드로잉·미술 PALETTE false");
        assertThat(jdbc.queryForList("select lower_bound || '~' || coalesce(upper_bound::text, '') "
                + "from seed_check.price_range order by display_order", String.class))
                .containsExactly("0~1", "1~30000", "30000~50000", "50000~100000", "100000~");
        flyway.clean();
    }
}
