package com.gachibook.image;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static com.gachibook.common.security.PrincipalType.OPERATOR;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import com.gachibook.support.TestImages;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

class ImagePurposeTest extends ApiTestBase {

    private static final byte[] PHOTO = TestImages.encode("jpeg", 40, 20);

    @BeforeEach
    void accounts() {
        members.putMember(5, HostStatus.ACTIVE);
        operators.put(1, Role.OPERATIONS);
    }

    @ParameterizedTest
    @CsvSource({"host,PROFILE,profile", "host,PROGRAM,program", "admin,BANNER,banner", "admin,NOTICE,notice"})
    void 용도별_폴더에_저장한다(String area, String purpose, String folder) throws Exception {
        String url = expectCreated(upload(area, purpose)).get("url").asString();

        assertThat(url).matches("http://localhost:8080/files/images/" + folder + "/[0-9a-f-]{36}\\.jpg");
        assertThat(getFile(url).statusCode()).isEqualTo(200);
    }

    @ParameterizedTest
    @CsvSource({"host,BANNER", "host,NOTICE", "admin,PROFILE", "admin,PROGRAM"})
    void 그_영역에서_쓸_수_없는_용도는_거절한다(String area, String purpose) throws Exception {
        JsonNode error = expectError(upload(area, purpose), 400, "VALIDATION_FAILED");

        assertThat(error.at("/fieldErrors/0/field").asString()).isEqualTo("purpose");
    }

    @Test
    void 용도가_없거나_모르는_값이면_거절한다() throws Exception {
        JsonNode error = expectError(upload("host", null), 400, "VALIDATION_FAILED");
        assertThat(error.at("/fieldErrors/0/field").asString()).isEqualTo("purpose");
        expectError(upload("host", "../x"), 400, "BAD_REQUEST");
    }

    private HttpResponse<String> upload(String area, String purpose) throws Exception {
        return sendFile("/api/" + area + "/images", purpose, PHOTO,
                area.equals("host") ? bearer(MEMBER, 5) : bearer(OPERATOR, 1));
    }
}
