package com.gachibook.program.search;

import com.gachibook.category.PublicCategoryList.PublicCategory;
import com.gachibook.program.ConfirmMode;
import com.gachibook.program.ProgramLevel;
import com.gachibook.program.ProgramType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** 손님의 프로그램 상세 (007 program-search-api 3장) */
public record ProgramView(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String intro,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Photo> images,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "링크 미리보기에 쓸 작은 대표 사진")
        String previewImageUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PublicCategory category,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ProgramType type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ProgramLevel level,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int durationMinutes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int price,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ConfirmMode confirmMode,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "1회 최대 인원") int maxPartySize,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String inclusions,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String materials,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Place place,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) GuestHost host,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "시작 전 일정 전부. 가까운 순")
        List<UpcomingSchedule> schedules) {

    public record Photo(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String url,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int width,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int height) {
    }

    public record Place(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String roadAddress,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String detailAddress,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "시·군·구. 없는 지역은 시·도")
            String regionName) {
    }

    /** 로그인 없이 보이는 호스트 정보. 연락처와 사업자 정보는 넣지 않는다 (007 research R6) */
    public record GuestHost(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "호스트 번호. 목록의 hostId로 쓴다") long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String activityName,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String intro,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String profileImageUrl,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "첫 입점이 승인된 KST 달. 예: 2026-12")
            String activeSince,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "공간 사진. 없으면 빈 배열")
            List<String> spaceImageUrls) {
    }

    public record UpcomingSchedule(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ScheduleView.Status status,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int remainingSeats,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "회차의 시작 일시. 순서대로")
            List<Instant> sessions) {
    }
}
