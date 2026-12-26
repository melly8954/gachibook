package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ProgramApiTestBase;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 프로그램에 사진 붙이기 (006 FR-001, research R8) */
class ProgramImageTest extends ProgramApiTestBase {

    @Test
    void 자기가_올린_프로그램_사진만_붙일_수_있다() throws Exception {
        App host = host();
        long mine = newImage();
        long others = newImage(newMember("b@example.com").getId(), "PROGRAM");
        long profile = newImage(memberId(EMAIL), "PROFILE");

        for (long wrong : List.of(others, profile, 0L)) {
            expectInvalid(create(host, with(titleOnly(), "imageIds", List.of(mine, wrong))), "imageIds");
        }
        assertThat(count("program")).isZero();
    }

    @Test
    void 운영자가_올린_사진은_번호가_같은_회원이라도_붙일_수_없다() throws Exception {
        App host = host();
        long image = newImage();
        jdbc.sql("update stored_image set uploader_type = 'OPERATOR' where id = ?").param(image).update();

        expectInvalid(create(host, with(titleOnly(), "imageIds", List.of(image))), "imageIds");
    }

    @Test
    void 순서만_바꿔도_버전과_수정_시각이_오르고_첫_번째가_대표다() throws Exception {
        App host = host();
        long first = newImage();
        long second = newImage();
        Map<String, Object> form = with(fullForm(), "imageIds", List.of(first, second));
        long id = created(host, form);
        assertThat(coverUrl(host)).isEqualTo(imageUrl(detail(host, id), 0));

        time.advance(Duration.ofMinutes(1));
        JsonNode saved = expectOk(update(host, id, with(form, "imageIds", List.of(second, first)), 0));

        assertThat(saved.get("images").valueStream().map(image -> image.get("imageId").asLong()))
                .containsExactly(second, first);
        assertThat(saved.get("version").asLong()).isEqualTo(1);
        assertThat(programVersion(id)).isEqualTo(1);
        assertThat(programValue(id, "updated_at", java.sql.Timestamp.class).toInstant()).isEqualTo(time.instant());
        assertThat(coverUrl(host)).isEqualTo(imageUrl(saved, 0));
        expectError(update(host, id, form, 0), 409, "CONFLICT_MODIFIED");
    }

    // 007 research R8
    @Test
    void 목록의_대표_사진은_줄인_것이고_상세는_원본이다() throws Exception {
        App host = host();
        long image = newImage();
        jdbc.sql("update stored_image set resized = true where id = ?").param(image).update();
        long id = created(host, with(titleOnly(), "imageIds", List.of(image)));

        String original = imageUrl(detail(host, id), 0);
        assertThat(original).doesNotContain("-800");
        assertThat(coverUrl(host)).isEqualTo(original.replace(".jpg", "-800.jpg"));
    }

    private String coverUrl(App host) throws Exception {
        return expectOk(host.get(PROGRAMS)).get("items").get(0).get("coverImageUrl").asString();
    }

    private static String imageUrl(JsonNode program, int index) {
        return program.get("images").get(index).get("url").asString();
    }
}
