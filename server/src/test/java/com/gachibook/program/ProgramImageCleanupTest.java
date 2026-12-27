package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.image.ImageCleanupJob;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import com.gachibook.support.ProgramApiTestBase;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/** 쓰지 않는 프로그램 사진의 정리 (006 research R8) */
class ProgramImageCleanupTest extends ProgramApiTestBase {

    @Autowired
    ImageCleanupJob job;

    @Value("${gachibook.storage.local-dir}")
    Path files;

    private App host;

    // 다른 테스트가 올린 사진도 정리 대상이 되지 않게 비움
    @BeforeEach
    @AfterEach
    void clearImages() {
        jdbc.sql("update host set profile_image_id = null").update();
        jdbc.sql("delete from program_image").update();
        jdbc.sql("delete from notice_image").update();
        jdbc.sql("delete from banner").update();
        jdbc.sql("delete from stored_image").update();
    }

    @BeforeEach
    void login() throws Exception {
        host = host();
    }

    @Test
    void 어느_프로그램에도_없는_사진만_스물네_시간_뒤에_지운다() throws Exception {
        long copiedOnly = image();
        long current = image();
        long unsaved = image();
        long removed = image();
        long deletedProgram = image();
        long id = created(host, withImages(removed));
        expectOk(update(host, id, withImages(copiedOnly)));
        expectCreated(copy(host, id));
        expectOk(update(host, id, withImages(current)));
        long deleted = published(host, with(fullForm(), "imageIds", List.of(deletedProgram)));
        // fullForm이 만든, 파일이 없는 사진
        jdbc.sql("delete from stored_image where id > ?").param(deletedProgram).update();
        expectOk(unpublish(host, deleted));
        expectNull(delete(host, deleted));
        List<Path> gone = List.of(file(unsaved), file(removed));

        time.advance(Duration.ofHours(24).minusSeconds(1));
        job.run();
        assertThat(images()).containsExactly(copiedOnly, current, unsaved, removed, deletedProgram);

        time.advance(Duration.ofSeconds(1));
        job.run();
        assertThat(images()).containsExactly(copiedOnly, current, deletedProgram);
        assertThat(gone).allSatisfy(file -> assertThat(file).doesNotExist());
        assertThat(List.of(copiedOnly, current, deletedProgram)).allSatisfy(kept -> assertThat(file(kept)).exists());
    }

    @Test
    void 줄인_사진도_함께_지운다() throws Exception {
        Path original = file(image());
        String name = original.getFileName().toString().replace(".jpg", "");
        List<Path> all = List.of(original, original.resolveSibling(name + "-800.jpg"),
                original.resolveSibling(name + "-1600.jpg"));
        assertThat(all).allSatisfy(file -> assertThat(file).exists());
        time.advance(Duration.ofHours(24));

        job.run();

        assertThat(all).allSatisfy(file -> assertThat(file).doesNotExist());
    }

    @Test
    void 붙이는_중인_사진은_기다렸다가_남긴다() throws Exception {
        long id = created(host, titleOnly());
        long image = image();
        time.advance(Duration.ofHours(24));

        ConcurrentRequests.duringUncommitted(dataSource,
                Sql.of("select * from stored_image where id = " + image + " for share"),
                Sql.of("insert into program_image (program_id, position, image_id) values (" + id + ", 0, " + image
                        + ")"), () -> {
                    job.run();
                    return null;
                });

        assertThat(images()).containsExactly(image);
        assertThat(file(image)).exists();
    }

    @RepeatedTest(5)
    void 붙이기와_정리가_겹쳐도_붙은_사진의_파일은_있다() throws Exception {
        long id = created(host, titleOnly());
        long image = image();
        Path file = file(image);
        time.advance(Duration.ofHours(24));
        // 24시간이 지나 액세스 토큰이 끝남
        expectOk(login(host, EMAIL, PASSWORD));

        List<Integer> statuses = ConcurrentRequests.together(List.of(
                () -> update(host, id, withImages(image), 0).statusCode(), () -> {
                    job.run();
                    return 0;
                }));

        boolean attached = statuses.getFirst() == 200;
        assertThat(statuses.getFirst()).isIn(200, 400);
        assertThat(images()).hasSize(attached ? 1 : 0);
        assertThat(Files.exists(file)).isEqualTo(attached);
    }

    private long image() throws Exception {
        return uploaded(host, "PROGRAM");
    }

    private static Map<String, Object> withImages(Long... ids) {
        return with(titleOnly(), "imageIds", List.of(ids));
    }

    private List<Long> images() {
        return jdbc.sql("select id from stored_image order by id").query(Long.class).list();
    }

    private Path file(long image) {
        return files.resolve(jdbc.sql("select storage_key from stored_image where id = ?").param(image)
                .query(String.class).single());
    }
}
