package com.gachibook.common.response;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static com.gachibook.common.security.PrincipalType.OPERATOR;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.persistence.AlreadyProcessedException;
import com.gachibook.common.security.Role;
import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.mock.web.MockHttpServletRequest;

/** 관리자 콘솔은 합니다체, 나머지는 해요체 (002 research R11, ui-design 9장) */
class AdminErrorMessageTest extends ApiTestBase {

    @BeforeEach
    void accounts() {
        members.putMember(5, HostStatus.NONE);
        operators.put(1, Role.CONTENT);
    }

    @ParameterizedTest
    @EnumSource
    void 코드마다_두_말투의_문구가_있다(ErrorCode code) {
        assertThat(code.defaultMessage()).matches(".*요\\.");
        assertThat(code.adminMessage()).matches(".*(니다|시오)\\.").doesNotContain("요.");
    }

    @Test
    void 필터에서_막힌_요청() throws Exception {
        assertThat(expectError(get("/api/admin/probe"), 401, "UNAUTHENTICATED").get("message").asString())
                .isEqualTo(ErrorCode.UNAUTHENTICATED.adminMessage());
        assertThat(expectError(get("/api/probe/me"), 401, "UNAUTHENTICATED").get("message").asString())
                .isEqualTo(ErrorCode.UNAUTHENTICATED.defaultMessage());
        assertThat(expectError(get("/api/admin/probe/operations", cookie(OPERATOR, 1)), 403, "FORBIDDEN")
                .get("message").asString()).isEqualTo(ErrorCode.FORBIDDEN.adminMessage());
    }

    @Test
    void 컨트롤러와_오류_경로를_거친_요청() throws Exception {
        assertThat(expectError(get("/api/admin/none", cookie(OPERATOR, 1)), 404, "NOT_FOUND").get("message").asString())
                .isEqualTo(ErrorCode.NOT_FOUND.adminMessage());
        assertThat(expectError(get("/api/probe/none", cookie(MEMBER, 5)), 404, "NOT_FOUND").get("message").asString())
                .isEqualTo(ErrorCode.NOT_FOUND.defaultMessage());
        assertThat(expectError(get("/api/admin/filter-boom", cookie(OPERATOR, 1)), 500, "TEMPORARY_ERROR")
                .get("message").asString()).isEqualTo(ErrorCode.TEMPORARY_ERROR.adminMessage());
    }

    @Test
    void 이미_처리됨과_직접_넘긴_문구() {
        assertThat(message("/api/admin/x", new AlreadyProcessedException(HostStatus.LEFT)))
                .isEqualTo(ErrorCode.ALREADY_PROCESSED.adminMessage());
        assertThat(message("/api/x", new AlreadyProcessedException(HostStatus.LEFT)))
                .isEqualTo(ErrorCode.ALREADY_PROCESSED.defaultMessage());
        assertThat(message("/api/admin/x", new BusinessException(ErrorCode.NOT_FOUND, "직접 쓴 문구")))
                .isEqualTo("직접 쓴 문구");
        // 이름이 비슷한 다른 경로
        assertThat(message("/api/administrators", new BusinessException(ErrorCode.NOT_FOUND)))
                .isEqualTo(ErrorCode.NOT_FOUND.defaultMessage());
    }

    private static String message(String path, Exception e) {
        return ApiErrorResponses.forRequest(new MockHttpServletRequest("GET", path)).of(e).getBody().error().message();
    }
}
