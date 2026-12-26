package com.gachibook.member;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.MemberApiTestBase;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/** 개발 PC의 고정 코드로 가입 인증과 비밀번호 재설정 (001 research R16, 004 research R4, R5) */
@TestPropertySource(properties = "gachibook.login.fixed-code=000000")
class MemberFixedCodeTest extends MemberApiTestBase {

    private static final String FIXED = "000000";
    private static final String OTHER = "other@example.com";

    private final App client = new App();

    @Test
    void 가입_인증_코드는_고정_값이고_틀린_코드는_거절한다() throws Exception {
        expectOk(requestCode(client, EMAIL));
        assertThat(codeFromMail(EMAIL)).isEqualTo(FIXED);

        expectError(verifyCode(client, EMAIL, "111111"), 422, "SIGNUP_CODE_INVALID");
        expectOk(verifyCode(client, EMAIL, FIXED));
    }

    @Test
    void 코드를_요청하지_않은_이메일에는_고정_값도_쓸_수_없다() throws Exception {
        expectError(verifyCode(client, EMAIL, FIXED), 422, "SIGNUP_CODE_INVALID");
    }

    @Test
    void 재설정_링크는_마지막으로_요청한_회원의_것이고_한_번만_쓸_수_있다() throws Exception {
        newMember(EMAIL);
        newMember(OTHER);
        for (String email : new String[] {EMAIL, OTHER}) {
            expectOk(requestReset(client, email));
            assertThat(mails.take().text()).contains("http://web.test/password-reset/confirm#token=" + FIXED);
        }

        expectOk(client.post(AUTH + "password-resets/verify", body(Map.of("token", FIXED))));
        expectOk(confirmReset(client, FIXED, NEW_PASSWORD));

        expectOk(login(client, OTHER, NEW_PASSWORD));
        expectOk(login(client, EMAIL, PASSWORD));
        expectError(confirmReset(client, FIXED, NEW_PASSWORD), 422, "PASSWORD_RESET_LINK_INVALID");
    }
}
