package com.gachibook.notice;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 공지 본문의 이미지 (010 research R5, R6) */
class NoticeBodyImageTest extends NoticeTestBase {

    @Test
    void 본문의_사진을_줄인_사진의_주소와_크기로_준다() throws Exception {
        // 다른 운영자가 올린 사진도 붙일 수 있음
        long image = uploaded("NOTICE", SUPER_ADMIN);

        JsonNode created = created(body("안내\n\n![연휴 운영 시간표](image:" + image + ")", now()));

        JsonNode found = created.get("images").get(0);
        assertThat(created.get("images")).hasSize(1);
        assertThat(found.propertyNames()).containsExactlyInAnyOrder("imageId", "url", "width", "height");
        assertThat(found.get("imageId").asLong()).isEqualTo(image);
        assertThat(found.get("url").asString()).endsWith("-1600.jpg");
        assertThat(found.get("width").asInt()).isEqualTo(40);
        assertThat(found.get("height").asInt()).isEqualTo(20);
        assertThat(getFile(found.get("url").asString()).statusCode()).isEqualTo(200);
        long id = created.get("id").asLong();
        assertThat(expectOk(get(GUEST + "/" + id)).get("images")).isEqualTo(created.get("images"));
        assertThat(expectOk(get(HOST + "/" + id, bearer(MEMBER, HOST_ID))).get("images"))
                .isEqualTo(created.get("images"));
    }

    @Test
    void 서로_다른_사진을_10장까지_넣는다() throws Exception {
        List<Long> images = LongStream.range(0, 11).mapToObj(i -> newImage()).toList();

        JsonNode created = created(body(markdown(images.subList(0, 10)) + markdown(images.subList(0, 3)), draft()));

        assertThat(imageIds(created)).containsExactlyElementsOf(images.subList(0, 10));
        expectInvalid(create(body(markdown(images), draft())), "body");
    }

    @Test
    void 붙일_수_없는_사진은_거절한다() throws Exception {
        long banner = uploaded("BANNER", CONTENT);

        expectInvalid(create(body("![](image:" + banner + ")", draft())), "body");
        expectInvalid(create(body("![](image:999999)", draft())), "body");
        expectInvalid(create(body("![](image:99999999999999999999999)", draft())), "body");
        assertThat(jdbc.queryForObject("select count(*) from notice", Integer.class)).isZero();
    }

    @Test
    void 정한_표기가_아닌_사진은_찾지_않는다() throws Exception {
        long image = newImage();

        for (String body : List.of("![](https://example.com/a.jpg)", "![a](<image:" + image + ">)",
                "![a][1]\n\n[1]: image:" + image, "image:" + image)) {
            JsonNode created = created(body(body, draft()));
            assertThat(created.get("images")).as(body).isEmpty();
            assertThat(created.get("body").asString()).isEqualTo(body);
        }
    }

    @Test
    void 수정하면_본문에_있는_사진만_남는다() throws Exception {
        long removed = newImage();
        long kept = newImage();
        long added = newImage();
        long id = created(body(markdown(List.of(removed, kept)), draft())).get("id").asLong();

        assertThat(imageIds(expectOk(update(id, body(markdown(List.of(added, kept)), draft()), 0))))
                .containsExactly(kept, added);

        assertThat(jdbc.queryForList("select image_id from notice_image order by image_id", Long.class))
                .containsExactly(kept, added);
        expectOk(delete(id, 1));
        assertThat(jdbc.queryForObject("select count(*) from notice_image", Integer.class)).isZero();
    }

    private static Map<String, Object> body(String body, Map<String, Object> publish) {
        return with(form(publish), "body", body);
    }

    private static String markdown(List<Long> images) {
        return images.stream().map(id -> "![](image:" + id + ")\n\n").collect(Collectors.joining());
    }

    private static List<Long> imageIds(JsonNode notice) {
        return notice.get("images").valueStream().map(image -> image.get("imageId").asLong()).toList();
    }

    /** 올리는 절차 없이 만든 공지 사진 */
    private long newImage() {
        return jdbc.queryForObject("""
                insert into stored_image (storage_key, purpose, content_type, size_bytes, width, height,
                                          uploader_type, uploader_id, resized, created_at)
                values ('notice/' || gen_random_uuid() || '.jpg', 'NOTICE', 'image/jpeg', 100, 40, 20, 'OPERATOR', 1,
                        true, now()) returning id""", Long.class);
    }
}
