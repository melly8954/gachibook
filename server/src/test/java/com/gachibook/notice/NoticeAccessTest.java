package com.gachibook.notice;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static com.gachibook.common.security.PrincipalType.OPERATOR;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** 공지 API의 권한 (001 FR-023, 002 FR-001) */
class NoticeAccessTest extends NoticeTestBase {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            GET    | /api/admin/notices             | {}
            GET    | /api/admin/notices/1           | {}
            POST   | /api/admin/notices             | {"title":"제목","body":"본문","audience":"ALL","pinned":false,"operational":false,"publish":{"mode":"DRAFT"},"version":0}
            PUT    | /api/admin/notices/1           | {"title":"제목","body":"본문","audience":"ALL","pinned":false,"operational":false,"publish":{"mode":"DRAFT"},"version":0}
            POST   | /api/admin/notices/1/hide      | {"version":0}
            POST   | /api/admin/notices/1/show      | {"version":0}
            DELETE | /api/admin/notices/1?version=0 | {}
            """)
    void 운영_담당과_회원과_방문자는_관리할_수_없다(String method, String path, String body) throws Exception {
        expectError(sendJson(method, path, bearer(OPERATOR, OPERATIONS), body), 403, "FORBIDDEN");
        expectError(sendJson(method, path, bearer(MEMBER, HOST_ID), body), 401, "UNAUTHENTICATED");
        expectError(sendJson(method, path, request -> request, body), 401, "UNAUTHENTICATED");
    }

    @ParameterizedTest
    @ValueSource(longs = {CONTENT, SUPER_ADMIN})
    void 콘텐츠_담당과_최고_관리자는_관리한다(long operator) throws Exception {
        long id = published("공지");

        expectOk(get(ADMIN, bearer(OPERATOR, operator)));
        expectOk(get(ADMIN + "/" + id, bearer(OPERATOR, operator)));
        expectCreated(sendJson("POST", ADMIN, bearer(OPERATOR, operator), mapper.writeValueAsString(form(draft()))));
        expectOk(sendJson("POST", ADMIN + "/" + id + "/hide", bearer(OPERATOR, operator), "{\"version\":0}"));
    }

    @Test
    void 손님_API는_로그인_없이_열린다() throws Exception {
        long id = published("공지");

        expectOk(get(GUEST));
        expectOk(get(GUEST + "/" + id));
    }

    @Test
    void 호스트_API는_호스트만_쓴다() throws Exception {
        long id = published("공지");

        for (String path : new String[] {HOST, HOST + "/" + id}) {
            expectOk(get(path, bearer(MEMBER, HOST_ID)));
            expectError(get(path, bearer(MEMBER, MEMBER_ID)), 403, "FORBIDDEN");
            expectError(get(path), 401, "UNAUTHENTICATED");
        }
    }
}
