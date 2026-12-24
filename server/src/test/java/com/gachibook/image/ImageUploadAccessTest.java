package com.gachibook.image;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static com.gachibook.common.security.PrincipalType.OPERATOR;

import com.gachibook.common.security.Role;
import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import com.gachibook.support.TestImages;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ImageUploadAccessTest extends ApiTestBase {

    private static final String HOST = "/api/host/images";
    private static final String ADMIN = "/api/admin/images";
    private static final byte[] PHOTO = TestImages.encode("jpeg", 40, 20);
    private static final byte[] TOO_LARGE = new byte[10 * 1024 * 1024 + 1];

    @BeforeEach
    void accounts() {
        members.putMember(5, HostStatus.ACTIVE);
        members.putMember(6, HostStatus.NONE);
        operators.put(1, Role.OPERATIONS);
    }

    @Test
    void 호스트는_호스트_경로만_쓴다() throws Exception {
        expectCreated(sendFile(HOST, "PROGRAM", PHOTO, bearer(MEMBER, 5)));
        expectError(sendFile(ADMIN, "BANNER", PHOTO, bearer(MEMBER, 5)), 401, "UNAUTHENTICATED");
    }

    @Test
    void 운영자는_관리자_경로만_쓴다() throws Exception {
        expectCreated(sendFile(ADMIN, "BANNER", PHOTO, bearer(OPERATOR, 1)));
        expectError(sendFile(HOST, "PROGRAM", PHOTO, bearer(OPERATOR, 1)), 401, "UNAUTHENTICATED");
    }

    @Test
    void 손님과_방문자는_올릴_수_없다() throws Exception {
        expectError(sendFile(HOST, "PROGRAM", PHOTO, bearer(MEMBER, 6)), 403, "FORBIDDEN");
        expectError(sendFile(HOST, "PROGRAM", PHOTO, request -> request), 401, "UNAUTHENTICATED");
    }

    @Test
    void 쿠키_로그인으로_올린_큰_사진은_413이다() throws Exception {
        expectError(sendFile(HOST, "PROGRAM", TOO_LARGE, request -> cookie(MEMBER, "MEMBER-5; XSRF-TOKEN=t")
                .apply(request).header("X-XSRF-TOKEN", "t")), 413, "IMAGE_TOO_LARGE");
    }

    @Test
    void CSRF_토큰_없이_올린_큰_사진도_500이_아니다() throws Exception {
        HttpResponse<String> response = sendFile(HOST, "PROGRAM", TOO_LARGE, cookie(MEMBER, 5));
        // 필터 순서에 따라 403이나 413 (001 quickstart 4장)
        if (response.statusCode() == 403) {
            expectError(response, 403, "CSRF_INVALID");
        } else {
            expectError(response, 413, "IMAGE_TOO_LARGE");
        }
    }
}
