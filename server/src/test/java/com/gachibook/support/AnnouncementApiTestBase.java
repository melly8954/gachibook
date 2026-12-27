package com.gachibook.support;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** 일정 안내 테스트의 기반 */
public abstract class AnnouncementApiTestBase extends NotificationApiTestBase {

    protected static String announcementsOf(long programId, long scheduleId) {
        return schedulesOf(programId) + "/" + scheduleId + "/announcements";
    }

    protected HttpResponse<String> announce(Client host, long programId, long scheduleId, String content)
            throws Exception {
        return host.post(announcementsOf(programId, scheduleId), body(Map.of("content", content)));
    }

    protected JsonNode announcements(Client host, long programId, long scheduleId) throws Exception {
        return expectOk(host.get(announcementsOf(programId, scheduleId)));
    }

    /** 응답의 안내 글. 비운 글은 null이다 */
    protected static List<String> contentsOf(JsonNode items) {
        return items.valueStream().map(item -> item.get("content")).map(one -> one.isNull() ? null : one.asString())
                .toList();
    }
}
