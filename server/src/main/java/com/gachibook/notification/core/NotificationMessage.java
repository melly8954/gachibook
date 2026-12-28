package com.gachibook.notification.core;

import com.gachibook.common.time.KoreanDateTime;
import java.time.Instant;

/**
 * 저장할 알림의 문구와 연결 대상 (009 contracts/messages.md)
 *
 * <p>손님의 이름과 호스트의 활동명은 받지 않는다. 탈퇴한 뒤 다른 사람의 알림함에 이름이 남지 않게 하기 위해서다(009 research R2).
 *
 * @param message 정해진 문장
 * @param detail 사유, 장소, 처리 기한처럼 덧붙이는 글. 개인정보를 지울 때 비운다. 없으면 null
 * @param bookingId 예약에 관한 알림이 아니면 null
 * @param announcementId 일정 안내로 만든 알림이 아니면 null
 * @param dedupeKey 한 번만 만들 알림이 아니면 null
 */
public record NotificationMessage(NotificationKind kind, String message, String detail, String targetPath,
        Long bookingId, Long announcementId, String dedupeKey) {

    private static final String HOST_APPLICATION_PATH = "/me/host-application";
    private static final String HOST_PROFILE_PATH = "/host/profile";

    private NotificationMessage(NotificationKind kind, String message, String detail, String targetPath,
            Long bookingId, String dedupeKey) {
        this(kind, message, detail, targetPath, bookingId, null, dedupeKey);
    }

    /**
     * 문구에 쓰는 예약의 내용
     *
     * @param number 예약 번호
     * @param title 지금의 프로그램 제목
     * @param sessionCount 과정형이면 2 이상
     */
    public record BookingInfo(long id, String number, String title, Instant firstStartAt, int sessionCount) {

        private String guestTime(Instant now) {
            return KoreanDateTime.forGuest(firstStartAt, now) + otherSessions();
        }

        private String hostTime() {
            return KoreanDateTime.forAdmin(firstStartAt) + otherSessions();
        }

        private String otherSessions() {
            return sessionCount > 1 ? " 외 " + (sessionCount - 1) + "회" : "";
        }
    }

    public static NotificationMessage bookingConfirmed(BookingInfo booking, Instant now) {
        return toGuest(NotificationKind.BOOKING_CONFIRMED, booking,
                "%s %s 예약이 확정됐어요.".formatted(booking.title(), booking.guestTime(now)), null);
    }

    public static NotificationMessage bookingRejected(BookingInfo booking, String reason) {
        return toGuest(NotificationKind.BOOKING_REJECTED, booking,
                "%s 예약이 거절됐어요.".formatted(booking.title()), reason);
    }

    public static NotificationMessage bookingExpired(BookingInfo booking) {
        return toGuest(NotificationKind.BOOKING_EXPIRED, booking,
                "%s 예약이 기한 안에 확정되지 않아 거절됐어요.".formatted(booking.title()), null);
    }

    public static NotificationMessage bookingCancelledByHost(BookingInfo booking, String reason) {
        return toGuest(NotificationKind.BOOKING_CANCELLED_BY_HOST, booking,
                "호스트가 %s 예약을 취소했어요.".formatted(booking.title()), reason);
    }

    public static NotificationMessage scheduleCancelled(BookingInfo booking, String reason, Instant now) {
        return toGuest(NotificationKind.SCHEDULE_CANCELLED, booking,
                "%s %s 일정이 취소됐어요.".formatted(booking.title(), booking.guestTime(now)), reason);
    }

    /**
     * 회차 전날 안내. 회차마다 하나다
     *
     * @param startAt 그 회차의 시작
     * @param address 도로명주소와 상세 주소
     */
    public static NotificationMessage sessionReminder(BookingInfo booking, int sessionNo, Instant startAt,
            String address, Instant now) {
        String subject = booking.sessionCount() > 1 ? "%s %d회차가".formatted(booking.title(), sessionNo)
                : booking.title() + subjectParticle(booking.title());
        return new NotificationMessage(NotificationKind.SESSION_REMINDER,
                "내일 %s에 %s 있어요.".formatted(KoreanDateTime.forGuest(startAt, now), subject), address,
                guestPath(booking), booking.id(),
                "%s:%d:%d".formatted(NotificationKind.SESSION_REMINDER, booking.id(), sessionNo));
    }

    /** @param content 호스트가 쓴 글 */
    public static NotificationMessage scheduleAnnouncement(BookingInfo booking, long announcementId, String content) {
        return new NotificationMessage(NotificationKind.SCHEDULE_ANNOUNCEMENT,
                "%s의 호스트가 안내를 보냈어요.".formatted(booking.title()), content, guestPath(booking), booking.id(),
                announcementId, null);
    }

    public static NotificationMessage noShowMarked(BookingInfo booking) {
        return toGuest(NotificationKind.NO_SHOW_MARKED, booking,
                "%s 예약이 참여하지 않은 것으로 표시됐어요.".formatted(booking.title()), null);
    }

    public static NotificationMessage noShowWithdrawn(BookingInfo booking) {
        return toGuest(NotificationKind.NO_SHOW_WITHDRAWN, booking,
                "%s 예약의 불참 표시가 철회됐어요.".formatted(booking.title()), null);
    }

    public static NotificationMessage hostApplicationApproved() {
        return new NotificationMessage(NotificationKind.HOST_APPLICATION_APPROVED, "호스트 입점이 승인됐어요.", null,
                HOST_APPLICATION_PATH, null, null);
    }

    public static NotificationMessage hostApplicationRejected(String reason) {
        return new NotificationMessage(NotificationKind.HOST_APPLICATION_REJECTED, "호스트 입점 신청이 반려됐어요.", reason,
                HOST_APPLICATION_PATH, null, null);
    }

    /** 호스트 승인 방식의 새 신청 */
    public static NotificationMessage bookingRequested(BookingInfo booking, int people, Instant dueAt) {
        return toHost(NotificationKind.BOOKING_REQUESTED, booking, "%s %s %s에 %d명이 신청했어요."
                .formatted(booking.number(), booking.title(), booking.hostTime(), people), dueText(dueAt), null);
    }

    public static NotificationMessage bookingAutoConfirmed(BookingInfo booking, int people) {
        return toHost(NotificationKind.BOOKING_AUTO_CONFIRMED, booking, "%s %s %s에 %d명 예약이 확정됐어요."
                .formatted(booking.number(), booking.title(), booking.hostTime(), people), null, null);
    }

    /** @param reason 손님이 고르거나 적은 사유. 없으면 null */
    public static NotificationMessage bookingCancelledByGuest(BookingInfo booking, String reason) {
        return toHost(NotificationKind.BOOKING_CANCELLED_BY_GUEST, booking, "%s 손님이 %s %s 예약을 취소했어요."
                .formatted(booking.number(), booking.title(), booking.hostTime()), reason, null);
    }

    public static NotificationMessage bookingPeopleReduced(BookingInfo booking, int before, int after) {
        return toHost(NotificationKind.BOOKING_PEOPLE_REDUCED, booking,
                "%s %s %s 예약 인원이 %d명에서 %d명으로 줄었어요."
                        .formatted(booking.number(), booking.title(), booking.hostTime(), before, after), null, null);
    }

    /** 처리 기한 임박. 예약마다 하나다 */
    public static NotificationMessage bookingDueSoon(BookingInfo booking, Instant dueAt) {
        return toHost(NotificationKind.BOOKING_DUE_SOON, booking,
                "%s %s 예약 신청의 처리 기한이 다가와요.".formatted(booking.number(), booking.title()), dueText(dueAt),
                "%s:%d".formatted(NotificationKind.BOOKING_DUE_SOON, booking.id()));
    }

    public static NotificationMessage nameChangeApproved() {
        return toHostProfile(NotificationKind.NAME_CHANGE_APPROVED, "활동명 변경이 승인됐어요.", null);
    }

    public static NotificationMessage nameChangeRejected(String reason) {
        return toHostProfile(NotificationKind.NAME_CHANGE_REJECTED, "활동명 변경 요청이 반려됐어요.", reason);
    }

    public static NotificationMessage hostSuspended(String reason) {
        return toHostProfile(NotificationKind.HOST_SUSPENDED, "호스트 활동이 정지됐어요.", reason);
    }

    public static NotificationMessage hostReleased() {
        return toHostProfile(NotificationKind.HOST_RELEASED, "활동 정지가 해제됐어요.", null);
    }

    /** @param title 지금의 프로그램 제목 */
    public static NotificationMessage programHidden(long programId, String title, String reason) {
        return toHostProgram(NotificationKind.PROGRAM_HIDDEN, programId,
                "운영자가 %s 프로그램을 비공개했어요.".formatted(title), reason);
    }

    /** @param title 지금의 프로그램 제목 */
    public static NotificationMessage programHidingReleased(long programId, String title) {
        return toHostProgram(NotificationKind.PROGRAM_HIDING_RELEASED, programId,
                "%s 프로그램의 운영자 비공개가 해제됐어요.".formatted(title), "다시 공개하면 손님에게 보여요.");
    }

    /** 전체 대상 운영 안내 공지 (010 FR-003) */
    public static NotificationMessage notice(long noticeId, String title) {
        return new NotificationMessage(NotificationKind.NOTICE, noticeText(title), null, "/notices/" + noticeId, null,
                null);
    }

    /** 호스트 대상 운영 안내 공지 (010 FR-003) */
    public static NotificationMessage hostNotice(long noticeId, String title) {
        return new NotificationMessage(NotificationKind.HOST_NOTICE, noticeText(title), null,
                "/host/notices?open=" + noticeId, null, null);
    }

    private static String noticeText(String title) {
        return "%s 공지가 올라왔어요.".formatted(title);
    }

    private static NotificationMessage toGuest(NotificationKind kind, BookingInfo booking, String message,
            String detail) {
        return new NotificationMessage(kind, message, detail, guestPath(booking), booking.id(), null);
    }

    private static NotificationMessage toHost(NotificationKind kind, BookingInfo booking, String message,
            String detail, String dedupeKey) {
        return new NotificationMessage(kind, message, detail, "/host/bookings/" + booking.id(), booking.id(),
                dedupeKey);
    }

    private static NotificationMessage toHostProfile(NotificationKind kind, String message, String detail) {
        return new NotificationMessage(kind, message, detail, HOST_PROFILE_PATH, null, null);
    }

    private static NotificationMessage toHostProgram(NotificationKind kind, long programId, String message,
            String detail) {
        return new NotificationMessage(kind, message, detail, "/host/programs/" + programId, null, null);
    }

    private static String guestPath(BookingInfo booking) {
        return "/bookings/" + booking.id();
    }

    private static String dueText(Instant dueAt) {
        return KoreanDateTime.forAdmin(dueAt) + "까지 처리해 주세요.";
    }

    // 한글이 아니면 읽는 소리를 알 수 없어 둘 다 적음
    private static String subjectParticle(String word) {
        char last = word.charAt(word.length() - 1);
        if (last < '가' || last > '힣') {
            return "이(가)";
        }
        return (last - '가') % 28 == 0 ? "가" : "이";
    }
}
