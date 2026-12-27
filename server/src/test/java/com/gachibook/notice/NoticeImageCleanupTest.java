package com.gachibook.notice;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.image.ImageCleanupJob;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/** 쓰지 않는 공지 사진의 정리 (010 research R5) */
class NoticeImageCleanupTest extends NoticeTestBase {

    @Autowired
    ImageCleanupJob job;

    @Value("${gachibook.storage.local-dir}")
    Path files;

    @Test
    void 어느_공지에도_없는_사진만_스물네_시간_뒤에_지운다() throws Exception {
        long used = uploaded("NOTICE", CONTENT);
        long removed = uploaded("NOTICE", CONTENT);
        long unsaved = uploaded("NOTICE", CONTENT);
        long id = created(withImages(used, removed)).get("id").asLong();
        expectOk(update(id, withImages(used), 0));
        List<Path> kept = filesOf(used);
        List<Path> gone = Stream.of(removed, unsaved).flatMap(image -> filesOf(image).stream()).toList();
        assertThat(kept).allSatisfy(file -> assertThat(file).exists());
        assertThat(gone).hasSize(6).allSatisfy(file -> assertThat(file).exists());

        clock.advance(Duration.ofHours(24).minusSeconds(1));
        job.run();
        assertThat(remaining(used, removed, unsaved)).containsExactly(used, removed, unsaved);

        clock.advance(Duration.ofSeconds(1));
        job.run();
        assertThat(remaining(used, removed, unsaved)).containsExactly(used);
        assertThat(gone).allSatisfy(file -> assertThat(file).doesNotExist());
        assertThat(kept).allSatisfy(file -> assertThat(file).exists());
    }

    @Test
    void 붙이는_중인_사진은_기다렸다가_남긴다() throws Exception {
        long image = uploaded("NOTICE", CONTENT);
        long id = inStatus(NoticeDisplayStatus.DRAFT);
        clock.advance(Duration.ofHours(24));

        ConcurrentRequests.duringUncommitted(dataSource,
                Sql.of("select * from stored_image where id = " + image + " for share"),
                Sql.of("insert into notice_image (notice_id, image_id) values (" + id + ", " + image + ")"), () -> {
                    job.run();
                    return null;
                });

        assertThat(remaining(image)).containsExactly(image);
        assertThat(filesOf(image)).allSatisfy(file -> assertThat(file).exists());
    }

    private static Map<String, Object> withImages(long... ids) {
        StringBuilder body = new StringBuilder("안내");
        for (long id : ids) {
            body.append("\n\n![](image:").append(id).append(')');
        }
        return with(form(draft()), "body", body.toString());
    }

    private List<Long> remaining(long... ids) {
        return Arrays.stream(ids).boxed().filter(id -> jdbc.queryForObject(
                "select count(*) from stored_image where id = ?", Integer.class, id) == 1).toList();
    }

    private List<Path> filesOf(long image) {
        Path original = files.resolve(jdbc.queryForObject("select storage_key from stored_image where id = ?",
                String.class, image));
        String name = original.getFileName().toString().replace(".jpg", "");
        return List.of(original, original.resolveSibling(name + "-800.jpg"),
                original.resolveSibling(name + "-1600.jpg"));
    }
}
