package com.gachibook.common.export;

import com.gachibook.booking.core.BookingStatus;
import com.gachibook.member.admin.AdminMemberStatus;

/** 파일에 적는 상태 이름 (011 research R7). 화면의 이름은 packages/shared의 STATUS_LABELS이고 테스트가 비교한다 */
public final class StatusName {

    private StatusName() {
    }

    public static String ofMember(AdminMemberStatus status) {
        return switch (status) {
            case ACTIVE -> "활성";
            case WITHDRAWING -> "탈퇴 유예";
        };
    }

    public static String ofBooking(BookingStatus status) {
        return switch (status) {
            case REQUESTED -> "신청됨";
            case CONFIRMED -> "확정됨";
            case REJECTED -> "거절됨";
            case CANCELLED_BY_GUEST -> "손님 취소";
            case CANCELLED_BY_HOST -> "호스트 취소";
            case COMPLETED -> "완료";
            case NO_SHOW -> "노쇼";
        };
    }
}
