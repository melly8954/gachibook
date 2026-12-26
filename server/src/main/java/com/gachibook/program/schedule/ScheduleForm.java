package com.gachibook.program.schedule;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/** 일정 저장 요청 (006 program-api 2장). 회차의 수와 일시는 {@link SessionRules}가 확인한다 */
public record ScheduleForm(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "시간 순서")
        @NotNull(message = "회차를 입력해 주세요.")
        @Size(max = SessionRules.MAX_SESSIONS, message = "회차는 {max}개까지 넣을 수 있어요.")
        @Valid List<@NotNull(message = START_REQUIRED) SessionForm> sessions,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = CAPACITY_MIN) @Min(value = 1, message = CAPACITY_MIN) Integer capacity,
        @Schema(types = {"integer", "null"}, format = "int64", description = "화면에서 본 버전. 수정할 때만 쓰고 그때는 필요하다")
        Long version) {

    static final String CAPACITY_MIN = "정원은 1명 이상이어야 해요.";
    private static final String START_REQUIRED = "시작 일시를 입력해 주세요.";

    public record SessionForm(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "분 단위까지만 받는다")
            @NotNull(message = START_REQUIRED) Instant startAt) {
    }

    List<Instant> startAts() {
        return sessions.stream().map(SessionForm::startAt).toList();
    }
}
