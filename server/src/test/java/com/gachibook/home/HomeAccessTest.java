package com.gachibook.home;

import com.gachibook.common.security.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** 홈, 배너, 추천 API의 권한 (001 FR-023, 002 FR-001) */
class HomeAccessTest extends HomeTestBase {

    @Test
    void 홈은_로그인_없이_열린다() throws Exception {
        expectOk(get(HOME));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            GET    | /api/admin/banners                          | {}
            GET    | /api/admin/banners/1                        | {}
            GET    | /api/admin/banners/next-order               | {}
            POST   | /api/admin/banners                          | {"imageId":1,"altText":"배너","linkType":"NONE","startsAt":"2027-01-01T00:00:00Z","endsAt":"2027-02-01T00:00:00Z","displayOrder":1}
            PUT    | /api/admin/banners/1                        | {"imageId":1,"altText":"배너","linkType":"NONE","startsAt":"2027-01-01T00:00:00Z","endsAt":"2027-02-01T00:00:00Z","displayOrder":1,"version":0}
            DELETE | /api/admin/banners/1?version=0              | {}
            GET    | /api/admin/recommended-programs             | {}
            POST   | /api/admin/recommended-programs             | {"programId":1,"startsAt":"2027-01-01T00:00:00Z","endsAt":"2027-02-01T00:00:00Z"}
            PUT    | /api/admin/recommended-programs/1           | {"startsAt":"2027-01-01T00:00:00Z","endsAt":"2027-02-01T00:00:00Z","version":0}
            PUT    | /api/admin/recommended-programs/order       | {"items":[]}
            DELETE | /api/admin/recommended-programs/1?version=0 | {}
            GET    | /api/admin/program-options                  | {}
            """)
    void 운영_담당과_회원과_방문자는_관리할_수_없다(String method, String path, String body) throws Exception {
        Staff operations = staff(Role.OPERATIONS);
        // 웹처럼 CSRF 쿠키를 먼저 받음
        expectOk(operations.get("/api/categories"));
        expectError(switch (method) {
            case "GET" -> operations.get(path);
            case "POST" -> operations.post(path, body);
            case "PUT" -> operations.put(path, body);
            default -> operations.delete(path);
        }, 403, "FORBIDDEN");
        App member = loggedIn(EMAIL);
        expectError(sendJson(method, path, request -> request.header("Authorization",
                "Bearer " + member.accessToken()), body), 401, "UNAUTHENTICATED");
        expectError(sendJson(method, path, request -> request.header("Authorization", "Bearer x"), body),
                401, "UNAUTHENTICATED");
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"CONTENT", "SUPER_ADMIN"})
    void 콘텐츠_담당과_최고_관리자는_관리한다(Role role) throws Exception {
        staff = staff(role);
        long program = shown(host(), "프로그램");

        newBanner("NONE", null);
        recommended(program);

        for (String path : new String[] {BANNERS, BANNERS + "/next-order", RECOMMENDATIONS, OPTIONS}) {
            expectOk(staff.get(path));
        }
    }
}
