package com.gachibook.notification.announcement;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 호스트가 보는 일정의 안내 (009 notification-api 5장) */
public record ScheduleAnnouncements(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "최신순") List<Item> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "지금 보내면 받을 손님 수") int recipientCount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "오늘 더 보낼 수 있는 횟수")
        int remainingToday,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "지금 보낼 수 있는지") boolean sendable) {

    @Schema(name = "SentAnnouncement")
    public record Item(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"},
                    description = "손님의 개인정보를 지워 비웠으면 null") String content,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "받은 손님 수") int recipientCount,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant sentAt) {

        static Item from(ScheduleAnnouncement sent) {
            return new Item(sent.getId(), sent.getContent(), sent.getRecipientCount(), sent.getCreatedAt());
        }
    }
}
