package com.gachibook.audit.action;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.support.AuditLogs;
import com.gachibook.support.AuditLogs.ActionLog;
import com.gachibook.support.OperatorApiTestBase;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 운영자 계정 처리의 작업 기록 (012 FR-005, FR-009) */
class OperatorActionLogTest extends OperatorApiTestBase {

    private static final String ROOT = "root@gachibook.example";
    private static final String EMAIL = "a@gachibook.example";

    private AuditLogs logs;
    private Browser admin;
    private long adminId;

    @BeforeEach
    void operator() throws Exception {
        logs = new AuditLogs(jdbc);
        admin = superAdmin();
        adminId = idOf(ROOT);
    }

    @Test
    void 계정의_처리를_남긴다() throws Exception {
        expectCreated(create("이담당", EMAIL));
        long id = idOf(EMAIL);
        String path = OPERATORS + "/" + id;
        expect("OPERATOR_CREATED", id, "이담당 (a@gachibook.example)", "이름: - → 이담당",
                "이메일: - → a@gachibook.example", "역할: - → 운영 담당, 콘텐츠 담당");

        JsonNode updated = expectOk(update(path, "박담당", "[\"CONTENT\"]", version(id)));
        expect("OPERATOR_UPDATED", id, "박담당 (a@gachibook.example)", "이름: 이담당 → 박담당",
                "역할: 운영 담당, 콘텐츠 담당 → 콘텐츠 담당");
        expectOk(update(path, "박담당", "[\"CONTENT\"]", updated.get("version").asLong()));
        expect("OPERATOR_UPDATED", id, "박담당 (a@gachibook.example)");

        expectOk(admin.post(path + "/deactivate", ""));
        expect("OPERATOR_DEACTIVATED", id, "박담당 (a@gachibook.example)", "상태: 활성 → 비활성");
        expectOk(admin.post(path + "/activate", ""));
        expect("OPERATOR_ACTIVATED", id, "박담당 (a@gachibook.example)", "상태: 비활성 → 활성");
        assertThat(logs.actionsOf(adminId)).hasSize(5);
    }

    @Test
    void 비밀번호와_OTP의_초기화는_바뀐_사실만_남긴다() throws Exception {
        Operator operator = enrolled(EMAIL, Role.OPERATIONS);
        long id = idOf(EMAIL);
        List<String> secrets = new java.util.ArrayList<>(List.of(operator.otpKey(), hash(id), otpSecret(id)));
        String path = OPERATORS + "/" + id;

        expectOk(admin.post(path + "/otp-reset", ""));
        expect("OPERATOR_OTP_RESET", id, "김운영 (a@gachibook.example)", "OTP: - → 바뀜");
        secrets.add(expectOk(admin.post(path + "/password-reset", "")).get("tempPassword").asString());
        expect("OPERATOR_PASSWORD_RESET", id, "김운영 (a@gachibook.example)", "비밀번호: - → 바뀜");
        secrets.add(hash(id));
        JsonNode created = expectCreated(create("이담당", "b@gachibook.example"));
        secrets.add(created.get("tempPassword").asString());
        secrets.add(hash(idOf("b@gachibook.example")));

        assertThat(logs.actionsOf(adminId)).hasSize(3);
        String all = String.join("\n", jdbc.sql("select a::text from audit_log a").query(String.class).list());
        assertThat(secrets).allSatisfy(secret -> assertThat(all).doesNotContain(secret));
    }

    @Test
    void 가장_긴_이름과_이메일도_남긴다() throws Exception {
        String name = "가".repeat(50);
        String email = "a".repeat(64) + "@" + "b".repeat(62) + "." + "c".repeat(61) + "." + "d".repeat(61) + ".ex";
        assertThat(email).hasSize(254);

        expectCreated(create(name, email));
        expectOk(admin.post(OPERATORS + "/" + idOf(email) + "/deactivate", ""));

        expect("OPERATOR_DEACTIVATED", idOf(email), name + " (" + email + ")", "상태: 활성 → 비활성");
    }

    @Test
    void 기록의_운영자는_처리할_때의_이름이다() throws Exception {
        expectOk(update(OPERATORS + "/" + adminId, "새이름", "[\"SUPER_ADMIN\"]", version(adminId)));
        expectCreated(create("이담당", EMAIL));
        jdbc.sql("update operator_account set name = '또다른이름', active = false where id = ?").param(adminId).update();

        assertThat(logs.actionsOf(adminId)).extracting(ActionLog::operatorName).containsExactly("김운영", "새이름");
        assertThat(logs.actionsOf(adminId)).extracting(ActionLog::operatorEmail).containsOnly(ROOT);
    }

    @Test
    void 거절된_처리는_남기지_않는다() throws Exception {
        newAccount(EMAIL, Role.OPERATIONS);
        long id = idOf(EMAIL);
        String path = OPERATORS + "/" + id;
        expectError(create("이담당", EMAIL), 400, "VALIDATION_FAILED");
        expectError(update(path, "박담당", "[\"CONTENT\"]", version(id) + 1), 409, "CONFLICT_MODIFIED");
        expectError(admin.post(path + "/activate", ""), 409, "ALREADY_PROCESSED");
        expectError(admin.post(path + "/otp-reset", ""), 409, "ALREADY_PROCESSED");
        expectError(admin.post(OPERATORS + "/" + adminId + "/deactivate", ""), 422, "OPERATOR_SELF_CHANGE_DENIED");
        expectError(admin.post(OPERATORS + "/0/password-reset", ""), 404, "NOT_FOUND");

        assertThat(logs.actionsOf(adminId)).isEmpty();
    }

    private void expect(String action, long id, String name, String... changes) {
        ActionLog log = logs.lastActionOf(adminId);
        assertThat(log.action()).isEqualTo(action);
        assertThat(log.targetType()).isEqualTo("OPERATOR");
        assertThat(log.targetId()).isEqualTo(id);
        assertThat(log.targetName()).isEqualTo(name);
        assertThat(log.memberId()).isNull();
        assertThat(log.reason()).isNull();
        assertThat(log.changes()).containsExactly(changes);
    }

    private HttpResponse<String> create(String name, String email) throws Exception {
        return admin.post(OPERATORS, "{\"name\":\"%s\",\"email\":\"%s\",\"roles\":[\"CONTENT\",\"OPERATIONS\"]}"
                .formatted(name, email));
    }

    private HttpResponse<String> update(String path, String name, String roles, long version) throws Exception {
        return admin.put(path, "{\"name\":\"%s\",\"roles\":%s,\"version\":%d}".formatted(name, roles, version));
    }

    private long version(long id) {
        return accounts.findById(id).orElseThrow().getVersion();
    }

    private String hash(long id) {
        return accounts.findById(id).orElseThrow().getPasswordHash();
    }

    // 저장한 비밀 값이 글로 나오는 모양
    private String otpSecret(long id) {
        return jdbc.sql("select encode(otp_secret, 'hex') from operator_account where id = ?").param(id)
                .query(String.class).single();
    }
}
