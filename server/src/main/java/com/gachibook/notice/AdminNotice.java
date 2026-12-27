package com.gachibook.notice;

import com.gachibook.image.UploadedImage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 관리자가 보는 공지 (010 home-api 3장) */
public record AdminNotice(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "마크다운 원문") String body,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "본문의 image:<번호>가 가리키는 사진")
        List<UploadedImage> images,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) NoticeAudience audience,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean pinned,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "운영 안내") boolean operational,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) NoticeDisplayStatus status,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "작성 중이면 null") Instant publishAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                description = "보낼 알림이 남았는지 여부. 숨긴 공지면 다시 보인 뒤에 보낸다") boolean notifyDue,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}, format = "date-time",
                description = "알림 보낸 시각. 보내지 않았으면 null") Instant notifiedAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "동시 수정 확인용") long version) {

    static AdminNotice of(Notice notice, List<UploadedImage> images, Instant now) {
        return new AdminNotice(notice.getId(), notice.getTitle(), notice.getBody(), images, notice.getAudience(),
                notice.isPinned(), notice.isOperational(), notice.statusAt(now), notice.getPublishAt(),
                notice.isNotifyDue(), notice.getNotifiedAt(), notice.getVersion());
    }
}
