package com.gachibook.program.search;

import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.search.SearchKeyword;
import com.gachibook.program.ProgramLevel;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** 값을 확인한 목록의 조건. 비어 있는 목록과 null은 조건이 없는 것이다 (007 research R3, R9) */
record ProgramSearchCondition(List<String> words, List<Long> categoryIds, SchedulePeriod period, String sido,
        List<String> regionCodes, List<ProgramLevel> levels, List<Long> priceRangeIds, boolean bookableOnly,
        ProgramSort sort, ProgramCursor cursor) {

    private static final int LAST_YEAR = 9999;

    static ProgramSearchCondition from(ProgramSearchRequest request) {
        requireReadable(request);
        ProgramSort sort = request.sort() == null ? ProgramSort.SCHEDULE
                : ProgramSort.find(request.sort()).orElse(null);
        List<ApiError.FieldError> errors = new ArrayList<>();
        SearchKeyword keyword = SearchKeyword.read(request.keyword(), errors);
        if (request.dateFrom() != null && request.dateTo() != null && request.dateFrom().isAfter(request.dateTo())) {
            errors.add(new ApiError.FieldError("dateTo", "끝 날짜는 시작 날짜와 같거나 뒤여야 해요."));
        }
        if (sort == null) {
            errors.add(new ApiError.FieldError("sort", "이 목록에서 쓸 수 없는 정렬이에요."));
        }
        if (!errors.isEmpty()) {
            throw BusinessException.invalidFields(errors);
        }
        return new ProgramSearchCondition(
                keyword.words(),
                orEmpty(request.categoryId()), SchedulePeriod.ofDates(request.dateFrom(), request.dateTo()),
                request.sido(), orEmpty(request.regionCode()), orEmpty(request.level()),
                orEmpty(request.priceRangeId()), Boolean.TRUE.equals(request.bookableOnly()), sort,
                request.cursor() == null ? null : ProgramCursor.decode(request.cursor(), sort));
    }

    /** 예약 가능한 것만 가까운 일정순으로 */
    static ProgramSearchCondition nearestBookable() {
        return new ProgramSearchCondition(List.of(), List.of(), SchedulePeriod.ALL, null, List.of(), List.of(),
                List.of(), true, ProgramSort.SCHEDULE, null);
    }

    // PostgreSQL이 받지 못해 500이 되는 값을 미리 거절. 문자열의 NUL과 범위를 넘는 날짜다
    private static void requireReadable(ProgramSearchRequest request) {
        boolean hasNul = Stream.concat(Stream.ofNullable(request.sido()),
                        orEmpty(request.regionCode()).stream())
                .anyMatch(text -> text != null && text.indexOf('\0') >= 0);
        if (hasNul || !isUsable(request.dateFrom()) || !isUsable(request.dateTo())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
    }

    private static boolean isUsable(LocalDate date) {
        return date == null || (date.getYear() >= 1 && date.getYear() <= LAST_YEAR);
    }

    private static <T> List<T> orEmpty(List<T> values) {
        return values == null ? List.of() : values;
    }
}
