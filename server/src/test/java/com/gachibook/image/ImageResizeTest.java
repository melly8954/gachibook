package com.gachibook.image;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static com.gachibook.common.security.PrincipalType.OPERATOR;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.image.ImageFiles.SizedImage;
import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import com.gachibook.support.TestImages;
import java.awt.Color;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.WritableRaster;
import java.io.ByteArrayOutputStream;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/** 카드와 상세가 쓸 작은 사진 만들기 (007 research R8) */
class ImageResizeTest extends ApiTestBase {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ImageFiles files;

    @Autowired
    StoredImageRepository images;

    @BeforeEach
    void accounts() {
        members.putMember(5, HostStatus.ACTIVE);
        operators.put(1, Role.CONTENT);
    }

    @ParameterizedTest
    @CsvSource({
        "PROGRAM,jpeg,2000,1000,800,400,1600,800",
        "PROFILE,jpeg,2000,1000,800,400,1600,800",
        "PROGRAM,png,2000,1333,800,533,1600,1066",
        "PROGRAM,webp,1000,2000,400,800,800,1600",
        // 큰 쪽만 원본보다 큰 경우와 둘 다 큰 경우
        "PROGRAM,jpeg,1200,600,800,400,1200,600",
        "PROGRAM,jpeg,40,20,40,20,40,20",
        "PROGRAM,png,8000,2,800,1,1600,1"
    })
    void 긴_변에_맞춰_줄인_JPG_두_장을_함께_저장한다(String purpose, String format, int width, int height,
            int smallWidth, int smallHeight, int largeWidth, int largeHeight) throws Exception {
        JsonNode data = upload(purpose, TestImages.encode(format, width, height));

        assertThat(data.get("width").asInt()).isEqualTo(width);
        assertThat(data.get("height").asInt()).isEqualTo(height);
        assertThat(resized(data)).isTrue();
        assertSize(jpeg(data, 800), smallWidth, smallHeight);
        assertSize(jpeg(data, 1600), largeWidth, largeHeight);
        StoredImage image = images.findById(data.get("imageId").asLong()).orElseThrow();
        assertThat(files.find(image, ImageSize.SMALL))
                .isEqualTo(new SizedImage(sized(data, 800), smallWidth, smallHeight));
        assertThat(files.find(image, ImageSize.LARGE))
                .isEqualTo(new SizedImage(sized(data, 1600), largeWidth, largeHeight));
    }

    @ParameterizedTest
    @ValueSource(strings = {"jpeg", "png", "webp"})
    void 줄여도_그림과_색이_그대로다(String format) throws Exception {
        JsonNode data = upload("PROGRAM", TestImages.encode(format, 2000, 1000));

        assertThat(TestImages.readCorners(jpeg(data, 800))).isEqualTo(TestImages.CORNERS);
        assertThat(TestImages.readCorners(jpeg(data, 1600))).isEqualTo(TestImages.CORNERS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"png", "webp"})
    void 투명한_곳은_흰색이다(String format) throws Exception {
        JsonNode data = upload("PROGRAM", TestImages.transparent(format, 2000, 1000));

        assertThat(TestImages.readCorners(jpeg(data, 800)))
                .isEqualTo(List.of(Color.RED, Color.GREEN, Color.BLUE, Color.WHITE));
    }

    @Test
    void 방향을_반영한_뒤에_줄인다() throws Exception {
        JsonNode data = upload("PROGRAM", TestImages.jpegWithExif(2000, 1000, 6));

        BufferedImage small = jpeg(data, 800);
        assertSize(small, 400, 800);
        // 방향 6으로 바로 세운 순서는 C, A, D, B (ImageMetadataTest)
        assertThat(TestImages.readCorners(small)).isEqualTo(List.of(TestImages.CORNERS.get(2),
                TestImages.CORNERS.get(0), TestImages.CORNERS.get(3), TestImages.CORNERS.get(1)));
    }

    @ParameterizedTest
    @CsvSource({"false,8", "true,8", "false,16", "true,16"})
    void 흑백_사진의_밝기가_바뀌지_않는다(boolean alpha, int bits) throws Exception {
        JsonNode data = upload("PROGRAM", grayPng(alpha, bits));

        // 밝기 값을 그대로 비교하려고 색 변환을 거치지 않고 읽음
        assertThat(jpeg(data, 800).getRaster().getSample(100, 100, 0)).isBetween(98, 102);
    }

    @Test
    void 줄인_사진이_없으면_원본의_주소와_크기를_준다() throws Exception {
        JsonNode data = upload("PROGRAM", TestImages.encode("png", 2000, 1000));
        long id = data.get("imageId").asLong();
        // 007 전에 올린 사진을 재현
        jdbc.update("update stored_image set resized = false where id = ?", id);

        assertThat(files.find(images.findById(id).orElseThrow(), ImageSize.SMALL))
                .isEqualTo(new SizedImage(data.get("url").asString(), 2000, 1000));
    }

    // 010 research R5
    @Test
    void 배너도_줄인_사진_두_장을_만든다() throws Exception {
        JsonNode data = expectCreated(sendFile("/api/admin/images", "BANNER",
                TestImages.encode("jpeg", 2000, 1000), bearer(OPERATOR, 1)));

        assertThat(resized(data)).isTrue();
        assertThat(getFile(sized(data, 800)).statusCode()).isEqualTo(200);
        assertThat(getFile(sized(data, 1600)).statusCode()).isEqualTo(200);
    }

    // 010 research R5
    @Test
    void 공지_사진도_줄인_사진_두_장을_만든다() throws Exception {
        JsonNode data = expectCreated(sendFile("/api/admin/images", "NOTICE",
                TestImages.encode("jpeg", 2000, 1000), bearer(OPERATOR, 1)));

        assertThat(resized(data)).isTrue();
        assertSize(jpeg(data, 800), 800, 400);
        assertSize(jpeg(data, 1600), 1600, 800);
    }

    private JsonNode upload(String purpose, byte[] file) throws Exception {
        return expectCreated(sendFile("/api/host/images", purpose, file, bearer(MEMBER, 5)));
    }

    private boolean resized(JsonNode data) {
        return jdbc.queryForObject("select resized from stored_image where id = ?", Boolean.class,
                data.get("imageId").asLong());
    }

    private String sized(JsonNode data, int side) {
        return data.get("url").asString().replaceAll("\\.[a-z]+$", "-" + side + ".jpg");
    }

    private BufferedImage jpeg(JsonNode data, int side) throws Exception {
        var file = getFile(sized(data, side));
        assertThat(file.statusCode()).isEqualTo(200);
        assertThat(ImageFormat.detect(file.body())).contains(ImageFormat.JPEG);
        return TestImages.decode(file.body());
    }

    private static void assertSize(BufferedImage image, int width, int height) {
        assertThat(image.getWidth()).isEqualTo(width);
        assertThat(image.getHeight()).isEqualTo(height);
    }

    /** 밝기가 모두 100(255 기준)인 흑백 PNG */
    private static byte[] grayPng(boolean alpha, int bits) throws Exception {
        int type = bits == 16 ? DataBuffer.TYPE_USHORT : DataBuffer.TYPE_BYTE;
        var colors = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_GRAY), alpha, false,
                alpha ? BufferedImage.TRANSLUCENT : BufferedImage.OPAQUE, type);
        WritableRaster pixels = colors.createCompatibleWritableRaster(1000, 1000);
        int scale = bits == 16 ? 257 : 1;
        for (int y = 0; y < 1000; y++) {
            for (int x = 0; x < 1000; x++) {
                pixels.setSample(x, y, 0, 100 * scale);
                if (alpha) {
                    pixels.setSample(x, y, 1, 255 * scale);
                }
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(colors, pixels, false, null), "png", out);
        return out.toByteArray();
    }
}
