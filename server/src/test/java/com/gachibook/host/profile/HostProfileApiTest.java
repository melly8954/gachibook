package com.gachibook.host.profile;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.HostApiTestBase;
import com.gachibook.support.TestImages;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/** 호스트 프로필 (005 FR-005) */
class HostProfileApiTest extends HostApiTestBase {

    private App host;

    @BeforeEach
    void approve() throws Exception {
        host = approvedHost(EMAIL, "흙과손");
    }

    @Test
    void 승인된_내용이_프로필이_된다() throws Exception {
        JsonNode profile = expectOk(host.get(PROFILE));

        assertThat(profile.propertyNames()).containsExactlyInAnyOrder("kind", "activityName", "intro", "phone",
                "businessName", "businessNumber", "profileImage", "spaceImages", "nameRequest", "version");
        assertThat(profile.get("kind").asString()).isEqualTo("BUSINESS");
        assertThat(profile.get("activityName").asString()).isEqualTo("흙과손");
        assertThat(profile.get("phone").asString()).isEqualTo("021234567");
        assertThat(profile.get("businessNumber").asString()).isEqualTo("1234567890");
        assertThat(profile.get("profileImage").isNull()).isTrue();
        assertThat(profile.get("nameRequest").isNull()).isTrue();
    }

    @Test
    void 저장하면_바로_반영되고_활동명은_바뀌지_않는다() throws Exception {
        Map<String, Object> form = profileForm(host);
        form.put("kind", "INDIVIDUAL");
        form.put("intro", "  새 소개  ");
        form.put("phone", "010-9876-5432");
        form.put("activityName", "다른이름");

        JsonNode saved = expectOk(host.put(PROFILE, body(form)));

        assertThat(saved.get("kind").asString()).isEqualTo("INDIVIDUAL");
        assertThat(saved.get("intro").asString()).isEqualTo("새 소개");
        assertThat(saved.get("phone").asString()).isEqualTo("01098765432");
        assertThat(saved.get("businessName").isNull()).isTrue();
        assertThat(saved.get("businessNumber").isNull()).isTrue();
        assertThat(saved.get("activityName").asString()).isEqualTo("흙과손");
        assertThat(saved.get("version").asLong()).isGreaterThan((long) form.get("version"));
        assertThat(expectOk(host.get(PROFILE))).isEqualTo(saved);
        // 회원의 연락처와는 따로 저장함 (research R10)
        assertThat(expectOk(host.me()).get("phone").asString()).isEqualTo("01012345678");
    }

    @Test
    void 먼저_바뀐_프로필은_덮어쓰지_않는다() throws Exception {
        Map<String, Object> old = profileForm(host);
        Map<String, Object> form = new HashMap<>(old);
        form.put("intro", "먼저 저장");
        expectOk(host.put(PROFILE, body(form)));

        expectError(host.put(PROFILE, body(old)), 409, "CONFLICT_MODIFIED");

        assertThat(expectOk(host.get(PROFILE)).get("intro").asString()).isEqualTo("먼저 저장");
    }

    @ParameterizedTest
    @CsvSource({"kind", "intro", "phone", "businessName", "businessNumber", "spaceImageIds", "version"})
    void 필요한_값이_없으면_거절한다(String field) throws Exception {
        Map<String, Object> form = profileForm(host);
        form.put(field, null);

        JsonNode error = expectError(host.put(PROFILE, body(form)), 400, "VALIDATION_FAILED");

        assertThat(error.get("fieldErrors")).hasSize(1);
        assertThat(error.at("/fieldErrors/0/field").asString()).isEqualTo(field);
    }

    @Test
    void 자기가_올린_사진을_붙이고_뺄_수_있다() throws Exception {
        long image = uploaded(host, "PROFILE");
        setProfileImage(host, image);

        JsonNode attached = expectOk(host.get(PROFILE)).get("profileImage");
        assertThat(attached.propertyNames()).containsExactlyInAnyOrder("imageId", "url", "width", "height");
        assertThat(attached.get("imageId").asLong()).isEqualTo(image);
        assertThat(getFile(attached.get("url").asString()).statusCode()).isEqualTo(200);

        setProfileImage(host, null);
        assertThat(expectOk(host.get(PROFILE)).get("profileImage").isNull()).isTrue();
    }

    @Test
    void 사진은_줄인_것의_주소와_크기로_준다() throws Exception {
        JsonNode uploaded = expectCreated(sendFile("/api/host/images", "PROFILE", TestImages.encode("png", 2000, 1333),
                request -> request.header("Authorization", "Bearer " + host.accessToken())));
        setProfileImage(host, uploaded.get("imageId").asLong());

        JsonNode attached = expectOk(host.get(PROFILE)).get("profileImage");
        String url = attached.get("url").asString();
        BufferedImage file = TestImages.decode(getFile(url).body());

        assertThat(url).isEqualTo(uploaded.get("url").asString().replace(".png", "-800.jpg"));
        assertThat(file.getWidth()).isEqualTo(800).isEqualTo(attached.get("width").asInt());
        assertThat(file.getHeight()).isEqualTo(533).isEqualTo(attached.get("height").asInt());
    }

    @Test
    void 남이_올렸거나_용도가_다르거나_없는_사진은_붙일_수_없다() throws Exception {
        long others = uploaded(approvedHost("b@example.com", "나무와손"), "PROFILE");
        long program = uploaded(host, "PROGRAM");

        for (long image : new long[] {others, program, program + 1000}) {
            Map<String, Object> form = profileForm(host);
            form.put("intro", "저장되지 않을 소개");
            form.put("profileImageId", image);
            JsonNode error = expectError(host.put(PROFILE, body(form)), 400, "VALIDATION_FAILED");
            assertThat(error.at("/fieldErrors/0/field").asString()).isEqualTo("profileImageId");
        }
        JsonNode profile = expectOk(host.get(PROFILE));
        assertThat(profile.get("profileImage").isNull()).isTrue();
        assertThat(profile.get("intro").asString()).isEqualTo("흙으로 그릇을 만들어요.");
    }

    @Test
    void 공간_사진은_정한_순서로_세_장까지_보인다() throws Exception {
        List<Long> images = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            images.add(uploaded(host, "PROFILE"));
        }
        List<Long> chosen = List.of(images.get(2), images.get(0), images.get(1));
        long before = (long) profileForm(host).get("version");

        saveSpaceImages(chosen);
        assertThat(profileForm(host).get("spaceImageIds")).isEqualTo(chosen);
        assertThat((long) profileForm(host).get("version")).isGreaterThan(before);
        // 순서만 바꿔도 겹침 제약에 걸리지 않음
        saveSpaceImages(chosen.reversed());
        assertThat(profileForm(host).get("spaceImageIds")).isEqualTo(chosen.reversed());

        long others = uploaded(approvedHost("b@example.com", "나무와손"), "PROFILE");
        for (List<Long> wrong : List.of(images, List.of(chosen.get(0), chosen.get(0)), List.of(others))) {
            Map<String, Object> form = profileForm(host);
            form.put("spaceImageIds", wrong);
            JsonNode error = expectError(host.put(PROFILE, body(form)), 400, "VALIDATION_FAILED");
            assertThat(error.at("/fieldErrors/0/field").asString()).isEqualTo("spaceImageIds");
        }
        saveSpaceImages(List.of());
        assertThat(expectOk(host.get(PROFILE)).get("spaceImages")).isEmpty();
    }

    private void saveSpaceImages(List<Long> imageIds) throws Exception {
        Map<String, Object> form = profileForm(host);
        form.put("spaceImageIds", imageIds);
        expectOk(host.put(PROFILE, body(form)));
    }

    @Test
    void 웹에서는_CSRF_헤더가_있어야_저장된다() throws Exception {
        Web web = new Web();
        expectOk(login(web, EMAIL, PASSWORD));
        String form = body(profileForm(web));

        expectError(web.copy().withoutCsrf().put(PROFILE, form), 403, "CSRF_INVALID");
        expectOk(web.put(PROFILE, form));
    }
}
