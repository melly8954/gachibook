package com.gachibook.image;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static org.assertj.core.api.Assertions.assertThat;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.exif.ExifDirectoryBase;
import com.drew.metadata.exif.GpsDirectory;
import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import com.gachibook.support.TestImages;
import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

class ImageMetadataTest extends ApiTestBase {

    @BeforeEach
    void host() {
        members.putMember(5, HostStatus.ACTIVE);
    }

    @Test
    void 촬영_위치와_방향_정보를_지운다() throws Exception {
        byte[] original = TestImages.jpegWithExif(40, 20, 6);
        assertThat(ImageMetadataReader.readMetadata(new ByteArrayInputStream(original))
                .getFirstDirectoryOfType(GpsDirectory.class).containsTag(GpsDirectory.TAG_LATITUDE)).isTrue();

        byte[] stored = getFile(upload(original).get("url").asString()).body();

        assertThat(ImageMetadataReader.readMetadata(new ByteArrayInputStream(stored))
                .getDirectoriesOfType(ExifDirectoryBase.class)).isEmpty();
    }

    // 원본의 왼쪽 위·오른쪽 위·왼쪽 아래·오른쪽 아래를 A·B·C·D라 할 때 바로 세운 뒤의 순서
    @ParameterizedTest
    @CsvSource({"1,ABCD", "2,BADC", "3,DCBA", "4,CDAB", "5,ACBD", "6,CADB", "7,DBCA", "8,BDAC"})
    void 방향을_픽셀에_반영하고_반영한_크기를_알려_준다(int orientation, String expected) throws Exception {
        JsonNode data = upload(TestImages.jpegWithExif(64, 32, orientation));

        boolean turned = orientation >= 5;
        assertThat(data.get("width").asInt()).isEqualTo(turned ? 32 : 64);
        assertThat(data.get("height").asInt()).isEqualTo(turned ? 64 : 32);

        var stored = TestImages.decode(getFile(data.get("url").asString()).body());
        assertThat(stored.getWidth()).isEqualTo(data.get("width").asInt());
        List<Color> corners = expected.chars().mapToObj(c -> TestImages.CORNERS.get(c - 'A')).toList();
        assertThat(TestImages.readCorners(stored)).isEqualTo(corners);
    }

    private JsonNode upload(byte[] file) throws Exception {
        return expectCreated(sendFile("/api/host/images", "PROFILE", file, bearer(MEMBER, 5)));
    }
}
