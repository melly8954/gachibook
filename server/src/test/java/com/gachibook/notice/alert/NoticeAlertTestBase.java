package com.gachibook.notice.alert;

import com.gachibook.common.security.Role;
import com.gachibook.support.NotificationApiTestBase;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 운영 안내 알림 테스트의 기반. 공지와 회원이 하나도 없다 */
abstract class NoticeAlertTestBase extends NotificationApiTestBase {

    static final String ADMIN = "/api/admin/notices";
    static final Map<String, Object> DRAFT = Map.of("mode", "DRAFT");
    static final Map<String, Object> PUBLISH_NOW = Map.of("mode", "NOW");

    @Autowired
    NoticeAlertJob job;

    Staff content;

    @BeforeEach
    void noticeData() {
        clearNotices();
        content = staff(Role.CONTENT);
    }

    // 다른 테스트에 공지를 남기지 않음
    @AfterEach
    void clearNotices() {
        jdbc.sql("truncate notice, notice_image, banner restart identity").update();
    }

    static Map<String, Object> at(Instant at) {
        return Map.of("mode", "SCHEDULED", "at", at.toString());
    }

    /** 전체 대상 운영 안내의 저장 요청 */
    static Map<String, Object> form(Map<String, Object> publish) {
        Map<String, Object> form = new LinkedHashMap<>();
        form.put("title", "서비스 점검 안내");
        form.put("body", "새벽에 점검합니다.");
        form.put("audience", "ALL");
        form.put("pinned", false);
        form.put("operational", true);
        form.put("publish", publish);
        return form;
    }

    JsonNode created(Map<String, Object> form) throws Exception {
        return expectCreated(content.post(ADMIN, body(form)));
    }

    /** 지금 버전으로 고침 */
    JsonNode updated(long id, Map<String, Object> form) throws Exception {
        return expectOk(content.put(ADMIN + "/" + id, body(with(form, "version", detail(id).get("version").asLong()))));
    }

    HttpResponse<String> changeVisibility(long id, String action, long version) throws Exception {
        return content.post(ADMIN + "/" + id + "/" + action, body(Map.of("version", version)));
    }

    void hidden(long id) throws Exception {
        expectOk(changeVisibility(id, "hide", detail(id).get("version").asLong()));
    }

    void shown(long id) throws Exception {
        expectOk(changeVisibility(id, "show", detail(id).get("version").asLong()));
    }

    JsonNode detail(long id) throws Exception {
        return expectOk(content.get(ADMIN + "/" + id));
    }

    static long id(JsonNode notice) {
        return notice.get("id").asLong();
    }

    /** 입점 절차 없이 바로 만든 호스트 */
    long newHost(String email, String status) {
        long id = newMember(email).getId();
        jdbc.sql("""
                insert into host (member_id, kind, activity_name, intro, phone, status, approved_at, version, created_at,
                                  updated_at)
                values (?, 'INDIVIDUAL', ?, '소개', '0212345678', ?, now(), 0, now(), now())""")
                .param(id).param("공방" + id).param(status).update();
        return id;
    }
}
