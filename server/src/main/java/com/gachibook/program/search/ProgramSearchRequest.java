package com.gachibook.program.search;

import com.gachibook.program.ProgramLevel;
import com.gachibook.program.ProgramType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/** 손님 목록의 요청 값. 모두 생략할 수 있다 (007 program-search-api 1장) */
public record ProgramSearchRequest(
        @Schema(description = "제목, 활동명, 소개에서 찾을 단어. 100자까지") String keyword,
        List<Long> categoryId,
        @Schema(description = "호스트 번호") Long hostId,
        @Schema(description = "첫 회차가 있는 날. KST이고 그날을 포함한다")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
        @Schema(description = "첫 회차가 있는 날. KST이고 그날을 포함한다")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
        @Schema(description = "시·도 코드 2자리. 그 시·도의 regionCode가 함께 있으면 전체로 보지 않는다") List<String> sido,
        @Schema(description = "시·군·구 코드 5자리") List<String> regionCode,
        List<ProgramLevel> level,
        List<Long> priceRangeId,
        List<ProgramType> type,
        @Schema(description = "신청 가능한 일정이 있는 것만") Boolean bookableOnly,
        @Schema(description = "schedule,asc(기본), publishedAt,desc, price,asc, price,desc") String sort,
        @Schema(description = "한 번에 받을 개수. 10(기본), 12") Integer size,
        @Schema(description = "앞 응답의 nextCursor") String cursor) {
}
