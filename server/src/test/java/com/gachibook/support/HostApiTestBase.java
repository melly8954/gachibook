package com.gachibook.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.login.AccessTokens;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.common.security.Role;
import com.gachibook.operator.account.OperatorAccount;
import com.gachibook.operator.account.OperatorAccountRepository;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 회원과 운영자가 함께 나오는 호스트 테스트의 기반 */
public abstract class HostApiTestBase extends MemberApiTestBase {

    protected static final String APPLICATION = "/api/me/host-application";
    protected static final String HOST_ME = "/api/host/me";
    protected static final String REVIEWS = "/api/admin/host-reviews";
    protected static final String PROFILE = "/api/host/profile";
    protected static final String NAME_REQUEST = "/api/host/activity-name-request";
    protected static final String RESIGNATION = "/api/host/resignation";
    protected static final String IMAGES = "/api/host/images";
    protected static final String HOSTS = "/api/admin/hosts";

    @Autowired
    protected OperatorAccountRepository operators;

    @Autowired
    private AccessTokens tokens;

    // 호스트 관련 테이블은 회원과 함께 비워짐
    @BeforeEach
    void clearOperators() {
        jdbc.sql("truncate operator_account, operator_session, host_review, host_suspension").update();
    }

    /** 가입하고 로그인한 회원 */
    protected App loggedIn(String email) throws Exception {
        newMember(email);
        App app = new App();
        expectOk(login(app, email, PASSWORD));
        return app;
    }

    protected long memberId(String email) {
        return members.findByEmail(email).orElseThrow().getId();
    }

    /** 사업자의 올바른 입점 신청. 칸을 바꿔 잘못된 요청을 만든다 */
    protected static Map<String, Object> businessForm(String activityName) {
        Map<String, Object> form = new LinkedHashMap<>();
        form.put("kind", "BUSINESS");
        form.put("activityName", activityName);
        form.put("intro", "흙으로 그릇을 만들어요.");
        form.put("phone", "02-123-4567");
        form.put("businessName", "흙과손 공방");
        form.put("businessNumber", "123-45-67890");
        return form;
    }

    protected HttpResponse<String> apply(Client client, String activityName) throws Exception {
        return client.post(APPLICATION, body(businessForm(activityName)));
    }

    /** 입점을 신청하고 심사 요청의 ID를 돌려줌 */
    protected long applied(Client client, String activityName) throws Exception {
        expectCreated(apply(client, activityName));
        return jdbc.sql("select max(id) from host_review").query(Long.class).single();
    }

    /** 입점이 승인된 호스트 */
    protected App approvedHost(String email, String activityName) throws Exception {
        App app = loggedIn(email);
        approved(applied(app, activityName));
        return app;
    }

    protected void approved(long reviewId) throws Exception {
        expectNull(approve(staff(Role.OPERATIONS), reviewId, version(reviewId)));
    }

    protected void rejected(long reviewId, String reason) throws Exception {
        expectNull(reject(staff(Role.OPERATIONS), reviewId, version(reviewId), reason));
    }

    protected long version(long reviewId) {
        return jdbc.sql("select version from host_review where id = ?").param(reviewId).query(Long.class).single();
    }

    protected HttpResponse<String> approve(Staff staff, long reviewId, long version) throws Exception {
        return staff.post(REVIEWS + "/" + reviewId + "/approval", body(Map.of("version", version)));
    }

    protected HttpResponse<String> reject(Staff staff, long reviewId, long version, String reason) throws Exception {
        Map<String, Object> form = new HashMap<>();
        form.put("version", version);
        form.put("reason", reason);
        return staff.post(REVIEWS + "/" + reviewId + "/rejection", body(form));
    }

    protected void expectNull(HttpResponse<String> response) {
        JsonNode data = expectOk(response);
        assertThat(data.isNull()).isTrue();
    }

    protected HttpResponse<String> requestName(Client client, String activityName) throws Exception {
        return client.put(NAME_REQUEST, body(Map.of("activityName", activityName)));
    }

    /** 활동명 변경을 요청하고 심사 요청의 ID를 돌려줌 */
    protected long nameRequested(Client client, String activityName) throws Exception {
        expectOk(requestName(client, activityName));
        return jdbc.sql("select max(id) from host_review").query(Long.class).single();
    }

    protected HttpResponse<String> suspend(Staff staff, long memberId, String reason) throws Exception {
        return staff.post(HOSTS + "/" + memberId + "/suspension", reason == null ? "{}" : body(Map.of("reason", reason)));
    }

    protected HttpResponse<String> release(Staff staff, long memberId) throws Exception {
        return staff.post(HOSTS + "/" + memberId + "/suspension-release", null);
    }

    /** 활동을 정지당한 상태로 바꿈 */
    protected void suspended(String email) throws Exception {
        expectNull(suspend(staff(Role.OPERATIONS), memberId(email), "문의에 답하지 않음"));
    }

    protected HttpResponse<String> resign(Client client) throws Exception {
        return client.post(RESIGNATION, "{}");
    }

    /** 사진을 올리고 그 ID를 돌려줌 */
    protected long uploaded(App app, String purpose) throws Exception {
        return expectCreated(sendFile(IMAGES, purpose, TestImages.encode("jpeg", 40, 20),
                request -> request.header("Authorization", "Bearer " + app.accessToken()))).get("imageId").asLong();
    }

    /** 지금 프로필을 그대로 담은 수정 요청. 칸을 바꿔 쓴다 */
    protected Map<String, Object> profileForm(Client client) throws Exception {
        JsonNode profile = expectOk(client.get(PROFILE));
        Map<String, Object> form = new LinkedHashMap<>();
        for (String field : List.of("kind", "intro", "phone", "businessName", "businessNumber")) {
            form.put(field, profile.get(field).isNull() ? null : profile.get(field).asString());
        }
        JsonNode image = profile.get("profileImage");
        form.put("profileImageId", image.isNull() ? null : image.get("imageId").asLong());
        form.put("spaceImageIds", profile.get("spaceImages").valueStream()
                .map(space -> space.get("imageId").asLong()).toList());
        form.put("version", profile.get("version").asLong());
        return form;
    }

    protected void setProfileImage(Client client, Long imageId) throws Exception {
        Map<String, Object> form = profileForm(client);
        form.put("profileImageId", imageId);
        expectOk(client.put(PROFILE, body(form)));
    }

    protected void setHostStatus(String email, String status) {
        assertThat(jdbc.sql("update host set status = ? where member_id = ?").param(status).param(memberId(email))
                .update()).isEqualTo(1);
    }

    /** 로그인을 마친 새 운영자. 로그인 절차는 002가 확인하므로 기록을 바로 만든다 */
    protected Staff staff(Role role) {
        String email = UUID.randomUUID() + "@gachibook.example";
        Instant now = time.instant();
        OperatorAccount account = new OperatorAccount("김운영", email, Set.of(role), "hash", now);
        account.changePassword("hash");
        account.enrollOtp(new byte[] {1}, 0);
        long id = operators.save(account).getId();
        UUID session = UUID.randomUUID();
        jdbc.sql("""
                insert into operator_session (id, operator_id, refresh_token_hash, session_epoch, otp_verified,
                                              created_at, last_used_at, expires_at)
                values (:id, :operator, :hash, :epoch, true, :now, :now, :expires)""")
                .param("id", session).param("operator", id).param("hash", session.toString().getBytes())
                .param("epoch", account.getSessionEpoch()).param("now", Timestamp.from(now))
                .param("expires", Timestamp.from(now.plus(Duration.ofHours(12)))).update();
        return new Staff(id, tokens.issue(PrincipalType.OPERATOR, id, session));
    }

    /** 관리자 콘솔에 로그인한 운영자. 로그인은 10분 동안만 쓸 수 있다 */
    protected class Staff extends CookieBrowser {

        private final long id;

        private Staff(long id, String accessToken) {
            super(HostApiTestBase.this);
            this.id = id;
            addCookie("gb_operator_access", accessToken, "/api/admin");
        }

        public long id() {
            return id;
        }
    }
}
