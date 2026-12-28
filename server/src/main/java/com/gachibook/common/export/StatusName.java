package com.gachibook.common.export;

import com.gachibook.booking.core.BookingStatus;
import com.gachibook.host.profile.HostStatus;
import com.gachibook.host.review.ReviewStatus;
import com.gachibook.member.admin.AdminMemberStatus;
import com.gachibook.notice.NoticeDisplayStatus;
import com.gachibook.program.ProgramDisplayStatus;

/**
 * 파일과 운영 기록에 적는 상태 이름 (011 research R7, 012 research R6)
 *
 * <p>화면의 이름은 packages/shared의 STATUS_LABELS이고 테스트가 비교한다.
 */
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
            case REQUESTED -> "확정 대기";
            case CONFIRMED -> "예약 확정";
            case REJECTED -> "예약 거절";
            case CANCELLED_BY_GUEST -> "손님 취소";
            case CANCELLED_BY_HOST -> "호스트 취소";
            case COMPLETED -> "참여 완료";
            case NO_SHOW -> "노쇼";
        };
    }

    public static String ofReview(ReviewStatus status) {
        return switch (status) {
            case PENDING -> "심사 중";
            case APPROVED -> "승인";
            case REJECTED -> "반려";
        };
    }

    public static String ofHost(HostStatus status) {
        return switch (status) {
            case ACTIVE -> "활동 중";
            case SUSPENDED -> "활동 정지";
            case RESIGNED -> "그만둠";
        };
    }

    public static String ofProgram(ProgramDisplayStatus status) {
        return switch (status) {
            case DRAFT -> "작성 중";
            case PUBLIC -> "공개";
            case PRIVATE -> "비공개";
            case OPERATOR_HIDDEN -> "운영자 비공개";
        };
    }

    public static String ofNotice(NoticeDisplayStatus status) {
        return switch (status) {
            case DRAFT -> "작성 중";
            case SCHEDULED -> "게시 예약";
            case PUBLISHED -> "게시";
            case HIDDEN -> "숨김";
        };
    }

    public static String ofOperator(boolean active) {
        return active ? "활성" : "비활성";
    }
}
