package com.gachibook.program;

import com.gachibook.common.response.ApiError.FieldError;
import java.util.ArrayList;
import java.util.List;

/** 공개할 때와 한 번 공개한 뒤 저장할 때 있어야 하는 항목 (006 FR-005, research R2) */
final class ProgramRequirements {

    private ProgramRequirements() {
    }

    /** 빠진 항목 전부. 상세 주소, 포함 사항, 준비물은 선택이라 넣지 않는다 */
    static List<FieldError> missing(ProgramContent content, ProgramPlace place, List<Long> imageIds) {
        List<FieldError> errors = new ArrayList<>();
        require(errors, content.getIntro(), "intro", "소개를 입력해 주세요.");
        require(errors, content.getCategoryId(), "categoryId", "카테고리를 골라 주세요.");
        require(errors, place, "roadAddress", "주소를 검색해 골라 주세요.");
        require(errors, imageIds.isEmpty() ? null : imageIds, "imageIds", "사진을 한 장 이상 올려 주세요.");
        require(errors, content.getPrice(), "price", "가격을 입력해 주세요.");
        require(errors, content.getType(), "type", "유형을 골라 주세요.");
        require(errors, content.getLevel(), "level", "난이도를 골라 주세요.");
        require(errors, content.getDurationMinutes(), "durationMinutes", "소요 시간을 입력해 주세요.");
        require(errors, content.getConfirmMode(), "confirmMode", "확정 방식을 골라 주세요.");
        require(errors, content.getMaxPartySize(), "maxPartySize", "최대 인원을 입력해 주세요.");
        require(errors, content.getBookingCloseHours(), "bookingCloseHours", "예약 마감을 입력해 주세요.");
        return errors;
    }

    private static void require(List<FieldError> errors, Object value, String field, String message) {
        if (value == null) {
            errors.add(new FieldError(field, message));
        }
    }
}
