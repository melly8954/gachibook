package com.gachibook.image;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import com.gachibook.support.TestImages;
import java.awt.Color;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

class ImageUploadValidationTest extends ApiTestBase {

    private static final int LIMIT = 10 * 1024 * 1024;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void host() {
        members.putMember(5, HostStatus.ACTIVE);
        // 다른 테스트의 호스트가 프로필 사진으로 쓰고 있을 수 있음
        jdbc.update("update host set profile_image_id = null");
        // 프로그램에 붙은 사진은 지울 수 없음
        jdbc.execute("""
                truncate program, program_image, program_schedule, schedule_session, booking, booking_history,
                         banner, recommended_program, schedule_announcement""");
        jdbc.update("delete from notice_image");
        jdbc.update("delete from stored_image");
    }

    @ParameterizedTest
    @CsvSource({"jpeg,image/jpeg", "png,image/png", "webp,image/webp"})
    void 올린_형식_그대로_저장하고_크기를_알려_준다(String format, String contentType) throws Exception {
        JsonNode data = expectCreated(upload(TestImages.encode(format, 40, 20)));

        assertThat(data.propertyNames()).containsExactlyInAnyOrder("imageId", "url", "width", "height");
        assertThat(data.get("width").asInt()).isEqualTo(40);
        assertThat(data.get("height").asInt()).isEqualTo(20);

        HttpResponse<byte[]> file = getFile(data.get("url").asString());
        assertThat(file.statusCode()).isEqualTo(200);
        assertThat(file.headers().firstValue("Content-Type")).hasValue(contentType);
        assertThat(TestImages.readCorners(TestImages.decode(file.body()))).isEqualTo(TestImages.CORNERS);

        Map<String, Object> row = jdbc.queryForMap("select * from stored_image where id = ?",
                data.get("imageId").asLong());
        assertThat(row).containsEntry("content_type", contentType)
                .containsEntry("purpose", "PROGRAM")
                .containsEntry("size_bytes", (long) file.body().length)
                .containsEntry("width", 40)
                .containsEntry("height", 20)
                .containsEntry("uploader_type", "MEMBER")
                .containsEntry("uploader_id", 5L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"png", "webp"})
    void 투명한_곳은_투명하게_남는다(String format) throws Exception {
        JsonNode data = expectCreated(upload(TestImages.transparent(format, 40, 20)));

        assertThat(TestImages.decode(getFile(data.get("url").asString()).body()).getRGB(35, 15) >>> 24).isZero();
    }

    @ParameterizedTest
    @CsvSource({"Lossy,VP8X", "Lossless,VP8L"})
    void WEBP의_손실과_무손실을_유지한다(String compression, String chunk) throws Exception {
        JsonNode data = expectCreated(upload(TestImages.webp(compression, 40, 20)));

        byte[] stored = getFile(data.get("url").asString()).body();
        assertThat(new String(stored, 12, 4, StandardCharsets.US_ASCII)).isEqualTo(chunk);
    }

    @Test
    void 사진이_아니거나_다른_형식이면_거절한다() throws Exception {
        // 파일 이름은 모두 a.jpg로 보낸다
        rejected(TestImages.encode("gif", 40, 20), 400, "IMAGE_INVALID_TYPE");
        rejected("사진이 아닌 글".getBytes(StandardCharsets.UTF_8), 400, "IMAGE_INVALID_TYPE");
        rejected(new byte[0], 400, "IMAGE_INVALID_TYPE");
    }

    @ParameterizedTest
    @ValueSource(strings = {"jpeg", "png", "webp"})
    void 앞부분만_맞고_내용이_깨진_파일은_거절한다(String format) throws Exception {
        rejected(Arrays.copyOf(TestImages.encode(format, 40, 20), 24), 400, "IMAGE_INVALID_TYPE");
    }

    @Test
    void 움직이는_WEBP는_거절한다() throws Exception {
        rejected(TestImages.animatedWebp(), 400, "IMAGE_INVALID_TYPE");
    }

    @Test
    void 인쇄용_색상의_JPG는_같은_색으로_남는다() throws Exception {
        JsonNode data = expectCreated(upload(TestImages.cmykJpeg()));

        assertThat(TestImages.readCorners(TestImages.decode(getFile(data.get("url").asString()).body())))
                .containsOnly(Color.RED);
    }

    @Test
    void 용량은_10MB까지_받는다() throws Exception {
        byte[] jpeg = TestImages.encode("jpeg", 40, 20);

        expectCreated(upload(Arrays.copyOf(jpeg, LIMIT)));
        rejected(Arrays.copyOf(jpeg, LIMIT + 1), 413, "IMAGE_TOO_LARGE");
        rejected(Arrays.copyOf(jpeg, 40 * 1024 * 1024), 413, "IMAGE_TOO_LARGE");
    }

    @Test
    void 가로와_세로는_각각_8000픽셀까지_받는다() throws Exception {
        expectCreated(upload(TestImages.encode("png", 8000, 2)));
        rejected(TestImages.encode("png", 8001, 2), 400, "IMAGE_TOO_LARGE_DIMENSION");
        rejected(TestImages.encode("png", 2, 8001), 400, "IMAGE_TOO_LARGE_DIMENSION");
    }

    @Nested
    @TestPropertySource(properties = "gachibook.image.max-file-size=1MB")
    class 용량_설정을_바꾸면 {

        @Test
        void 바꾼_값까지만_받는다() throws Exception {
            byte[] jpeg = TestImages.encode("jpeg", 40, 20);
            int limit = 1024 * 1024;

            expectCreated(upload(Arrays.copyOf(jpeg, limit)));
            rejected(Arrays.copyOf(jpeg, limit + 1), 413, "IMAGE_TOO_LARGE");
        }
    }

    private HttpResponse<String> upload(byte[] file) throws Exception {
        return sendFile("/api/host/images", "PROGRAM", file, bearer(MEMBER, 5));
    }

    private void rejected(byte[] file, int status, String code) throws Exception {
        Long before = jdbc.queryForObject("select count(*) from stored_image", Long.class);
        expectError(upload(file), status, code);
        assertThat(jdbc.queryForObject("select count(*) from stored_image", Long.class)).isEqualTo(before);
    }
}
