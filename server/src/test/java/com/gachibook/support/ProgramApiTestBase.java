package com.gachibook.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.program.schedule.ProgramScheduleRepository;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 프로그램 테스트의 기반. 프로그램 관련 테이블은 회원과 함께 비워진다 */
public abstract class ProgramApiTestBase extends HostApiTestBase {

    protected static final String PROGRAMS = "/api/host/programs";
    protected static final String ADMIN_PROGRAMS = "/api/admin/programs";
    protected static final String ADDRESS = "경기도 성남시 분당구 불정로 6";
    protected static final String SEJONG = "세종특별자치시 한누리대로 2130";

    private static final String CATEGORY_PREFIX = "시험-";

    @Autowired
    protected FakeAddressSearch addresses;

    @Autowired
    protected ProgramScheduleRepository schedules;

    @BeforeEach
    void resetPrograms() {
        jdbc.sql("delete from category where name like ?").param(CATEGORY_PREFIX + "%").update();
        addresses.reset();
    }

    /** 활동 중인 호스트. 회원의 이메일은 {@link #EMAIL}이다 */
    protected App host() throws Exception {
        return approvedHost(EMAIL, "흙과손");
    }

    protected long newCategory() {
        return jdbc.sql("""
                insert into category (name, icon, display_order, hidden, version, created_at, updated_at)
                values (?, 'AMPHORA', 100, false, 0, now(), now()) returning id""")
                .param(CATEGORY_PREFIX + UUID.randomUUID().toString().substring(0, 8)).query(Long.class).single();
    }

    protected void hideCategory(long id) {
        assertThat(jdbc.sql("update category set hidden = true where id = ?").param(id).update()).isEqualTo(1);
    }

    /** 회원이 올린 사진. 올리는 절차는 001이 확인하므로 기록을 바로 만든다 */
    protected long newImage(long memberId, String purpose) {
        return jdbc.sql("""
                insert into stored_image (storage_key, purpose, content_type, size_bytes, width, height,
                                          uploader_type, uploader_id, created_at)
                values (?, ?, 'image/jpeg', 100, 40, 20, 'MEMBER', ?, now()) returning id""")
                .param(purpose.toLowerCase() + "/" + UUID.randomUUID() + ".jpg").param(purpose).param(memberId)
                .query(Long.class).single();
    }

    /** {@link #EMAIL} 호스트가 올린 프로그램 사진 */
    protected long newImage() {
        return newImage(memberId(EMAIL), "PROGRAM");
    }

    /** 제목만 있는 저장 요청 */
    protected static Map<String, Object> titleOnly() {
        Map<String, Object> form = new LinkedHashMap<>();
        form.put("title", "4주 도자기 정규반");
        return form;
    }

    /** {@link #EMAIL} 호스트가 바로 공개할 수 있는 내용. 칸을 바꿔 잘못된 요청을 만든다 */
    protected Map<String, Object> fullForm() {
        Map<String, Object> form = titleOnly();
        form.put("intro", "물레로 그릇을 만들어요.");
        form.put("categoryId", newCategory());
        form.put("roadAddress", ADDRESS);
        form.put("detailAddress", "2층");
        form.put("imageIds", List.of(newImage()));
        form.put("price", 180000);
        form.put("type", "COURSE");
        form.put("level", "BEGINNER");
        form.put("durationMinutes", 150);
        form.put("inclusions", "흙, 유약");
        form.put("materials", "앞치마");
        form.put("confirmMode", "APPROVAL");
        form.put("maxPartySize", 6);
        form.put("bookingCloseHours", 24);
        return form;
    }

    protected static Map<String, Object> with(Map<String, Object> form, String field, Object value) {
        Map<String, Object> changed = new LinkedHashMap<>(form);
        changed.put(field, value);
        return changed;
    }

    protected HttpResponse<String> create(Client client, Map<String, Object> form) throws Exception {
        return client.post(PROGRAMS, body(form));
    }

    protected long created(Client client, Map<String, Object> form) throws Exception {
        return expectCreated(create(client, form)).get("id").asLong();
    }

    protected HttpResponse<String> update(Client client, long id, Map<String, Object> form, long version)
            throws Exception {
        return client.put(PROGRAMS + "/" + id, body(with(form, "version", version)));
    }

    /** 지금 버전으로 저장 */
    protected HttpResponse<String> update(Client client, long id, Map<String, Object> form) throws Exception {
        return update(client, id, form, programVersion(id));
    }

    protected HttpResponse<String> publish(Client client, long id, long version) throws Exception {
        return client.post(PROGRAMS + "/" + id + "/publication", body(Map.of("version", version)));
    }

    protected HttpResponse<String> publish(Client client, long id) throws Exception {
        return publish(client, id, programVersion(id));
    }

    protected HttpResponse<String> unpublish(Client client, long id) throws Exception {
        return client.post(PROGRAMS + "/" + id + "/unpublication", "{}");
    }

    protected HttpResponse<String> copy(Client client, long id) throws Exception {
        return client.post(PROGRAMS + "/" + id + "/copy", "{}");
    }

    protected HttpResponse<String> delete(App app, long id, long version) throws Exception {
        return send("DELETE", PROGRAMS + "/" + id + "?version=" + version,
                request -> request.header("Authorization", "Bearer " + app.accessToken()));
    }

    protected HttpResponse<String> delete(App app, long id) throws Exception {
        return delete(app, id, programVersion(id));
    }

    protected JsonNode detail(Client client, long id) throws Exception {
        return expectOk(client.get(PROGRAMS + "/" + id));
    }

    protected long published(Client client, Map<String, Object> form) throws Exception {
        long id = created(client, form);
        expectOk(publish(client, id));
        return id;
    }

    protected long programVersion(long id) {
        return programValue(id, "version", Long.class);
    }

    /** 프로그램 행의 값. 비어 있으면 null */
    protected <T> T programValue(long id, String column, Class<T> type) {
        return jdbc.sql("select " + column + " from program where id = ?").param(id).query(type).list().getFirst();
    }

    /** 운영자의 비공개 */
    protected HttpResponse<String> hide(Staff staff, long id, String reason) throws Exception {
        return staff.post(ADMIN_PROGRAMS + "/" + id + "/hiding",
                reason == null ? "{}" : body(Map.of("reason", reason)));
    }

    /** 운영자의 비공개 해제 */
    protected HttpResponse<String> releaseHiding(Staff staff, long id) throws Exception {
        return staff.post(ADMIN_PROGRAMS + "/" + id + "/hiding-release", null);
    }

    /** 운영자가 비공개한 상태로 바꿈. 비공개 자체를 확인하지 않는 테스트가 쓴다 */
    protected void hideByOperator(long id, String reason) {
        jdbc.sql("""
                update program set operator_hidden_reason = ?,
                                   status = case status when 'PUBLIC' then 'PRIVATE' else status end
                 where id = ?""").param(reason).param(id).update();
    }

    /** 지금부터 after만큼 뒤에 회차가 하나씩 시작하는 일정 */
    protected ProgramSchedule newSchedule(long programId, Duration... after) {
        Instant now = time.instant();
        return schedules.save(new ProgramSchedule(programId, 10, List.of(after).stream().map(now::plus).toList()));
    }

    protected void cancelSchedule(ProgramSchedule schedule) {
        jdbc.sql("update program_schedule set cancelled_at = now(), cancel_reason = '사정' where id = ?")
                .param(schedule.getId()).update();
    }

    protected static String schedulesOf(long programId) {
        return PROGRAMS + "/" + programId + "/schedules";
    }

    /** 지금부터 after만큼 뒤에 회차가 하나씩 시작하는 일정의 저장 요청. 정원은 10 */
    protected Map<String, Object> scheduleForm(Duration... after) {
        Instant now = time.instant();
        Map<String, Object> form = new LinkedHashMap<>();
        form.put("sessions", List.of(after).stream().map(d -> Map.of("startAt", now.plus(d).toString())).toList());
        form.put("capacity", 10);
        return form;
    }

    protected HttpResponse<String> createSchedule(Client client, long programId, Map<String, Object> form)
            throws Exception {
        return client.post(schedulesOf(programId), body(form));
    }

    protected HttpResponse<String> updateSchedule(Client client, long programId, long id, Map<String, Object> form,
            long version) throws Exception {
        return client.put(schedulesOf(programId) + "/" + id, body(with(form, "version", version)));
    }

    protected HttpResponse<String> changeCapacity(Client client, long programId, long id, int capacity, long version)
            throws Exception {
        return client.put(schedulesOf(programId) + "/" + id + "/capacity",
                body(Map.of("capacity", capacity, "version", version)));
    }

    protected HttpResponse<String> cancelSchedule(Client client, long programId, long id, String reason, long version)
            throws Exception {
        return client.post(schedulesOf(programId) + "/" + id + "/cancellation",
                body(Map.of("reason", reason, "version", version)));
    }

    protected HttpResponse<String> deleteSchedule(App app, long programId, long id, long version) throws Exception {
        return send("DELETE", schedulesOf(programId) + "/" + id + "?version=" + version,
                request -> request.header("Authorization", "Bearer " + app.accessToken()));
    }

    protected static List<String> errorFields(JsonNode error) {
        return error.get("fieldErrors").valueStream().map(field -> field.get("field").asString()).toList();
    }

    protected void expectInvalid(HttpResponse<String> response, String... fields) {
        assertThat(errorFields(expectError(response, 400, "VALIDATION_FAILED"))).containsExactlyInAnyOrder(fields);
    }
}
