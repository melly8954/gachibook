package com.gachibook.program.admin;

import com.gachibook.program.ProgramDetail.ProgramCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 운영자의 프로그램 목록에서 고를 조건 (011 A-10) */
public record AdminProgramFilterOptions(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "표시 순서. 숨긴 것도 있다")
        List<ProgramCategory> categories) {
}
