package com.gachibook.host.profile;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.image.ImageCleanupJob;
import com.gachibook.member.withdrawal.MemberPurgeJob;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import com.gachibook.support.HostApiTestBase;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/** 쓰지 않는 프로필 사진의 정리 (005 research R9) */
class ProfileImageCleanupTest extends HostApiTestBase {

    @Autowired
    ImageCleanupJob job;

    @Autowired
    MemberPurgeJob purges;

    @Value("${gachibook.storage.local-dir}")
    Path files;

    private App host;

    // 다른 테스트가 올린 사진도 정리 대상이 되지 않게 비움
    @BeforeEach
    @AfterEach
    void clearImages() {
        jdbc.sql("update host set profile_image_id = null").update();
        jdbc.sql("delete from host_space_image").update();
        jdbc.sql("delete from notice_image").update();
        jdbc.sql("delete from banner").update();
        jdbc.sql("delete from stored_image").update();
    }

    @BeforeEach
    void login() throws Exception {
        host = approvedHost(EMAIL, "흙과손");
    }

    @Test
    void 쓰지_않는_사진만_스물네_시간_뒤에_지운다() throws Exception {
        long replaced = uploaded(host, "PROFILE");
        setProfileImage(host, replaced);
        long unsaved = uploaded(host, "PROFILE");
        long used = uploaded(host, "PROFILE");
        setProfileImage(host, used);
        Path replacedFile = file(replaced);
        Path unsavedFile = file(unsaved);

        time.advance(Duration.ofHours(24).minusSeconds(1));
        job.run();
        assertThat(images()).containsExactly(replaced, unsaved, used);

        time.advance(Duration.ofSeconds(1));
        job.run();
        assertThat(images()).containsExactly(used);
        assertThat(replacedFile).doesNotExist();
        assertThat(unsavedFile).doesNotExist();
        assertThat(file(used)).exists();
    }

    @Test
    void 공간_사진도_붙어_있는_동안은_남기고_빼면_지운다() throws Exception {
        long space = uploaded(host, "PROFILE");
        Map<String, Object> form = profileForm(host);
        form.put("spaceImageIds", List.of(space));
        expectOk(host.put(PROFILE, body(form)));
        time.advance(Duration.ofHours(24));

        job.run();
        assertThat(images()).containsExactly(space);

        // 24시간이 지나 액세스 토큰이 끝남
        expectOk(login(host, EMAIL, PASSWORD));
        form = profileForm(host);
        form.put("spaceImageIds", List.of());
        expectOk(host.put(PROFILE, body(form)));
        job.run();
        assertThat(images()).isEmpty();
    }

    @Test
    void 줄인_사진도_함께_지운다() throws Exception {
        List<Path> all = allFiles(uploaded(host, "PROFILE"));
        assertThat(all).allSatisfy(file -> assertThat(file).exists());
        time.advance(Duration.ofHours(24));

        job.run();

        assertThat(images()).isEmpty();
        assertThat(all).allSatisfy(file -> assertThat(file).doesNotExist());
    }

    @Test
    void 줄인_사진을_만들지_않은_사진은_원본만_지운다() throws Exception {
        long image = uploaded(host, "PROFILE");
        List<Path> all = allFiles(image);
        // 007 전에 올린 사진을 재현. 줄인 파일을 남겨 두어 건드리지 않는지 확인
        jdbc.sql("update stored_image set resized = false where id = ?").param(image).update();
        time.advance(Duration.ofHours(24));

        job.run();

        assertThat(images()).isEmpty();
        assertThat(all.stream().map(Files::exists)).containsExactly(false, true, true);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    void 세_파일_중_하나를_지우지_못하면_다음_번에_모두_지운다(int failing) throws Exception {
        long image = uploaded(host, "PROFILE");
        List<Path> all = allFiles(image);
        // 안에 파일이 있는 폴더는 지울 수 없음
        Files.delete(all.get(failing));
        Path inside = Files.createDirectories(all.get(failing)).resolve("a.txt");
        Files.writeString(inside, "a");
        time.advance(Duration.ofHours(24));

        job.run();
        assertThat(images()).containsExactly(image);

        Files.delete(inside);
        job.run();
        assertThat(images()).isEmpty();
        assertThat(all).allSatisfy(file -> assertThat(file).doesNotExist());
    }

    @Test
    void 그만둔_호스트의_사진은_남는다() throws Exception {
        long image = uploaded(host, "PROFILE");
        setProfileImage(host, image);
        expectNull(resign(host));

        time.advance(Duration.ofDays(30));
        job.run();

        assertThat(images()).containsExactly(image);
    }

    @Test
    void 한_장을_지우지_못해도_나머지는_지우고_다음_번에_다시_한다() throws Exception {
        long failing = uploaded(host, "PROFILE");
        long other = uploaded(host, "PROFILE");
        Path file = file(failing);
        // 안에 파일이 있는 폴더는 지울 수 없음
        Files.delete(file);
        Path inside = Files.createDirectories(file).resolve("a.txt");
        Files.writeString(inside, "a");
        time.advance(Duration.ofHours(24));

        job.run();
        assertThat(images()).containsExactly(failing);
        assertThat(other).isNotEqualTo(failing);

        Files.delete(inside);
        job.run();
        assertThat(images()).isEmpty();
        assertThat(file).doesNotExist();
    }

    @Test
    void 붙이는_중인_사진은_기다렸다가_남긴다() throws Exception {
        long image = uploaded(host, "PROFILE");
        Path file = file(image);
        time.advance(Duration.ofHours(24));
        Sql attach = Sql.of("select * from stored_image where id = " + image + " for share");

        ConcurrentRequests.duringUncommitted(dataSource, attach,
                Sql.of("update host set profile_image_id = " + image), () -> {
                    job.run();
                    return null;
                });

        assertThat(images()).containsExactly(image);
        assertThat(file).exists();
    }

    @RepeatedTest(5)
    void 붙이기와_정리가_겹쳐도_붙은_사진의_파일은_있다() throws Exception {
        long image = uploaded(host, "PROFILE");
        Path file = file(image);
        Map<String, Object> form = profileForm(host);
        form.put("profileImageId", image);
        time.advance(Duration.ofHours(24));
        // 24시간이 지나 액세스 토큰이 끝남
        expectOk(login(host, EMAIL, PASSWORD));

        List<Integer> statuses = ConcurrentRequests.together(List.of(() -> {
            HttpResponse<String> response = host.put(PROFILE, body(form));
            return response.statusCode();
        }, () -> {
            job.run();
            return 0;
        }));

        boolean attached = statuses.getFirst() == 200;
        assertThat(statuses.getFirst()).isIn(200, 400);
        assertThat(images()).hasSize(attached ? 1 : 0);
        assertThat(Files.exists(file)).isEqualTo(attached);
    }

    @Test
    void 개인정보가_지워진_회원의_사진은_바로_지운다() throws Exception {
        Map<String, Object> form = profileForm(host);
        form.put("profileImageId", uploaded(host, "PROFILE"));
        form.put("spaceImageIds", List.of(uploaded(host, "PROFILE")));
        expectOk(host.put(PROFILE, body(form)));
        expectOk(withdraw(host));
        time.advance(Duration.ofDays(7).minusHours(1));
        App other = approvedHost("b@example.com", "나무와손");
        long others = uploaded(other, "PROFILE");
        long recent = uploaded(other, "PROFILE");
        // 탈퇴 직전에 올린 사진을 재현
        jdbc.sql("update stored_image set uploader_id = ? where id = ?").param(memberId(EMAIL)).param(recent).update();
        time.advance(Duration.ofHours(1));

        job.run();
        assertThat(images()).hasSize(4);

        purges.run();
        job.run();
        assertThat(images()).containsExactly(others);
    }

    private List<Long> images() {
        return jdbc.sql("select id from stored_image order by id").query(Long.class).list();
    }

    /** 원본, 800px, 1,600px 순서 */
    private List<Path> allFiles(long image) {
        Path original = file(image);
        String name = original.getFileName().toString().replace(".jpg", "");
        return List.of(original, original.resolveSibling(name + "-800.jpg"),
                original.resolveSibling(name + "-1600.jpg"));
    }

    private Path file(long image) {
        return files.resolve(jdbc.sql("select storage_key from stored_image where id = ?").param(image)
                .query(String.class).single());
    }
}
