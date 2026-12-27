package com.gachibook.home.banner;

import static com.gachibook.common.security.PrincipalType.OPERATOR;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.image.ImageCleanupJob;
import com.gachibook.support.ApiTestBase;
import com.gachibook.support.TestImages;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;

/** 쓰지 않는 배너 사진의 정리 (010 research R5) */
class BannerImageCleanupTest extends ApiTestBase {

    private static final String BANNERS = "/api/admin/banners";

    @Autowired
    ImageCleanupJob job;

    @Autowired
    JdbcTemplate jdbc;

    @Value("${gachibook.storage.local-dir}")
    Path files;

    @BeforeEach
    void data() {
        operators.put(1, Role.CONTENT);
        operators.put(2, Role.SUPER_ADMIN);
        clock.setTo(Instant.parse("2027-03-10T03:00:00Z"));
        clearBanners();
    }

    @AfterEach
    void clearBanners() {
        jdbc.update("delete from banner");
    }

    @Test
    void 어느_배너에도_없는_사진만_스물네_시간_뒤에_지운다() throws Exception {
        long used = uploaded(1);
        long replaced = uploaded(1);
        long unsaved = uploaded(1);
        // 다른 운영자가 올린 사진도 붙일 수 있음
        long id = expectCreated(sendJson("POST", BANNERS, bearer(OPERATOR, 2), form(replaced))).get("id").asLong();
        expectOk(sendJson("PUT", BANNERS + "/" + id, bearer(OPERATOR, 2), form(used)));
        List<Path> kept = filesOf(used);
        List<Path> gone = Stream.of(replaced, unsaved).flatMap(image -> filesOf(image).stream()).toList();
        assertThat(kept).allMatch(Files::exists);
        assertThat(gone).hasSize(6).allMatch(Files::exists);

        clock.advance(Duration.ofHours(24).minusSeconds(1));
        job.run();
        assertThat(remaining(used, replaced, unsaved)).containsExactly(used, replaced, unsaved);

        clock.advance(Duration.ofSeconds(1));
        job.run();
        assertThat(remaining(used, replaced, unsaved)).containsExactly(used);
        assertThat(gone).noneMatch(Files::exists);
        assertThat(kept).allMatch(Files::exists);
    }

    private long uploaded(long operator) throws Exception {
        return expectCreated(sendFile("/api/admin/images", "BANNER", TestImages.encode("jpeg", 40, 20),
                bearer(OPERATOR, operator))).get("imageId").asLong();
    }

    private static String form(long image) {
        return """
                {"imageId":%d,"altText":"배너","linkType":"NONE","linkId":null,"displayOrder":1,"version":0,
                 "startsAt":"2027-01-01T00:00:00Z","endsAt":"2028-01-01T00:00:00Z"}""".formatted(image);
    }

    private List<Long> remaining(Long... ids) {
        return Stream.of(ids).filter(id -> jdbc.queryForObject("select count(*) from stored_image where id = ?",
                Integer.class, id) == 1).toList();
    }

    private List<Path> filesOf(long image) {
        Path original = files.resolve(jdbc.queryForObject("select storage_key from stored_image where id = ?",
                String.class, image));
        String name = original.getFileName().toString().replace(".jpg", "");
        return List.of(original, original.resolveSibling(name + "-800.jpg"),
                original.resolveSibling(name + "-1600.jpg"));
    }
}
