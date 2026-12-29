package com.gachibook.notification.core;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.notification.core.NotificationMessage.BookingInfo;
import java.time.Instant;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

/** 알림의 문구와 연결 대상 (009 contracts/messages.md) */
class NotificationMessageTest {

    private static final Instant NOW = Instant.parse("2026-12-19T03:00:00Z");
    private static final Instant START = Instant.parse("2026-12-20T05:00:00Z");
    private static final Instant DUE = Instant.parse("2026-12-19T15:30:00Z");
    private static final BookingInfo SINGLE = booking("도자기 체험", START, 1);
    private static final BookingInfo COURSE = booking("4주 도자기 정규반", START, 4);

    private static BookingInfo booking(String title, Instant startAt, int sessionCount) {
        return new BookingInfo(7, "G-261220-0001", title, startAt, sessionCount);
    }

    record Expected(NotificationMessage actual, NotificationKind kind, String message, String detail, String path) {
    }

    // 종류를 더하면 이 목록에도 더함
    static List<Expected> messages() {
        return List.of(
                new Expected(NotificationMessage.bookingConfirmed(SINGLE, NOW), NotificationKind.BOOKING_CONFIRMED,
                        "도자기 체험 12월 20일 (일) 오후 2:00 예약이 확정됐어요.", null, "/bookings/7"),
                new Expected(NotificationMessage.bookingRejected(SINGLE, "사정"), NotificationKind.BOOKING_REJECTED,
                        "도자기 체험 예약이 거절됐어요.", "사정", "/bookings/7"),
                new Expected(NotificationMessage.bookingExpired(SINGLE), NotificationKind.BOOKING_EXPIRED,
                        "도자기 체험 예약이 기한 안에 확정되지 않아 거절됐어요.", null, "/bookings/7"),
                new Expected(NotificationMessage.bookingCancelledByHost(SINGLE, "사정"),
                        NotificationKind.BOOKING_CANCELLED_BY_HOST, "호스트가 도자기 체험 예약을 취소했어요.", "사정",
                        "/bookings/7"),
                new Expected(NotificationMessage.scheduleCancelled(COURSE, "사정", NOW),
                        NotificationKind.SCHEDULE_CANCELLED,
                        "4주 도자기 정규반 12월 20일 (일) 오후 2:00 외 3회 일정이 취소됐어요.", "사정", "/bookings/7"),
                new Expected(NotificationMessage.sessionReminder(SINGLE, 1, START, "불정로 6 2층", NOW),
                        NotificationKind.SESSION_REMINDER, "내일 12월 20일 (일) 오후 2:00에 도자기 체험이 있어요.",
                        "불정로 6 2층", "/bookings/7"),
                new Expected(NotificationMessage.scheduleAnnouncement(SINGLE, 3, "주차가 어려워요."),
                        NotificationKind.SCHEDULE_ANNOUNCEMENT, "도자기 체험의 호스트가 안내를 보냈어요.", "주차가 어려워요.",
                        "/bookings/7"),
                new Expected(NotificationMessage.noShowMarked(SINGLE), NotificationKind.NO_SHOW_MARKED,
                        "도자기 체험 예약이 참여하지 않은 것으로 표시됐어요.", null, "/bookings/7"),
                new Expected(NotificationMessage.noShowWithdrawn(SINGLE), NotificationKind.NO_SHOW_WITHDRAWN,
                        "도자기 체험 예약의 불참 표시가 철회됐어요.", null, "/bookings/7"),
                new Expected(NotificationMessage.hostApplicationApproved(),
                        NotificationKind.HOST_APPLICATION_APPROVED, "호스트 입점이 승인됐어요.", null,
                        "/me/host-application"),
                new Expected(NotificationMessage.hostApplicationRejected("사정"),
                        NotificationKind.HOST_APPLICATION_REJECTED, "호스트 입점 신청이 반려됐어요.", "사정",
                        "/me/host-application"),
                new Expected(NotificationMessage.bookingRequested(COURSE, 2, DUE), NotificationKind.BOOKING_REQUESTED,
                        "G-261220-0001 4주 도자기 정규반 2026-12-20 14:00 외 3회에 2명이 신청했어요.",
                        "2026-12-20 00:30까지 처리해 주세요.", "/host/bookings/7"),
                new Expected(NotificationMessage.bookingAutoConfirmed(SINGLE, 2),
                        NotificationKind.BOOKING_AUTO_CONFIRMED,
                        "G-261220-0001 도자기 체험 2026-12-20 14:00에 2명 예약이 확정됐어요.", null, "/host/bookings/7"),
                new Expected(NotificationMessage.bookingCancelledByGuest(SINGLE, "일정 변경"),
                        NotificationKind.BOOKING_CANCELLED_BY_GUEST,
                        "G-261220-0001 손님이 도자기 체험 2026-12-20 14:00 예약을 취소했어요.", "일정 변경",
                        "/host/bookings/7"),
                new Expected(NotificationMessage.bookingPeopleReduced(SINGLE, 3, 1),
                        NotificationKind.BOOKING_PEOPLE_REDUCED,
                        "G-261220-0001 도자기 체험 2026-12-20 14:00 예약 인원이 3명에서 1명으로 줄었어요.", null,
                        "/host/bookings/7"),
                new Expected(NotificationMessage.bookingDueSoon(SINGLE, DUE), NotificationKind.BOOKING_DUE_SOON,
                        "G-261220-0001 도자기 체험 예약 신청의 처리 기한이 다가와요.",
                        "2026-12-20 00:30까지 처리해 주세요.", "/host/bookings/7"),
                new Expected(NotificationMessage.nameChangeApproved(), NotificationKind.NAME_CHANGE_APPROVED,
                        "활동명 변경이 승인됐어요.", null, "/host/profile"),
                new Expected(NotificationMessage.nameChangeRejected("사정"), NotificationKind.NAME_CHANGE_REJECTED,
                        "활동명 변경 요청이 반려됐어요.", "사정", "/host/profile"),
                new Expected(NotificationMessage.hostSuspended("사정"), NotificationKind.HOST_SUSPENDED,
                        "호스트 활동이 정지됐어요.", "사정", "/host/profile"),
                new Expected(NotificationMessage.hostReleased(), NotificationKind.HOST_RELEASED,
                        "활동 정지가 해제됐어요.", null, "/host/profile"),
                new Expected(NotificationMessage.programHidden(3, "도자기 체험", "사정"),
                        NotificationKind.PROGRAM_HIDDEN, "운영자가 도자기 체험 프로그램을 비공개했어요.", "사정",
                        "/host/programs/3"),
                new Expected(NotificationMessage.programHidingReleased(3, "도자기 체험"),
                        NotificationKind.PROGRAM_HIDING_RELEASED, "도자기 체험 프로그램의 운영자 비공개가 해제됐어요.",
                        "다시 공개하면 손님에게 보여요.", "/host/programs/3"),
                new Expected(NotificationMessage.notice(3, "서비스 점검 안내"), NotificationKind.NOTICE,
                        "서비스 점검 안내 공지가 올라왔어요.", null, "/notices/3"),
                new Expected(NotificationMessage.hostNotice(3, "정산 일정 안내"), NotificationKind.HOST_NOTICE,
                        "정산 일정 안내 공지가 올라왔어요.", null, "/host/notices?open=3"));
    }

    @ParameterizedTest
    @MethodSource("messages")
    void 종류마다_정한_문구와_경로다(Expected expected) {
        NotificationMessage actual = expected.actual();
        assertThat(actual.kind()).isEqualTo(expected.kind());
        assertThat(actual.message()).isEqualTo(expected.message());
        assertThat(actual.detail()).isEqualTo(expected.detail());
        assertThat(actual.targetPath()).isEqualTo(expected.path());
        assertThat(actual.bookingId()).isEqualTo(expected.path().endsWith("/7") ? 7L : null);
    }

    @Test
    void 모든_종류의_문구를_확인한다() {
        assertThat(messages().stream().map(Expected::kind)).containsExactlyInAnyOrder(NotificationKind.values());
    }

    @ParameterizedTest
    @EnumSource(NotificationKind.class)
    void 알림함은_경로의_영역과_같다(NotificationKind kind) {
        String path = messages().stream().filter(expected -> expected.kind() == kind).findFirst().orElseThrow().path();
        assertThat(kind.getInbox()).isEqualTo(path.startsWith("/host/") ? Inbox.HOST : Inbox.CUSTOMER);
        assertThat(kind.getPushTitle()).isNotBlank();
    }

    @Test
    void 끌_수_있는_푸시는_둘이다() {
        assertThat(Stream.of(NotificationKind.values()).filter(NotificationKind::isPushOptional))
                .containsExactlyInAnyOrder(NotificationKind.SESSION_REMINDER, NotificationKind.BOOKING_DUE_SOON);
    }

    @ParameterizedTest
    @CsvSource({"도자기 체험,도자기 체험이", "도자기,도자기가", "Pottery,Pottery이(가)", "도자기 101,도자기 101이(가)",
            "도자기 체험!,도자기 체험!이(가)"})
    void 조사는_제목의_마지막_글자에_맞춘다(String title, String subject) {
        assertThat(NotificationMessage.sessionReminder(booking(title, START, 1), 1, START, "주소", NOW).message())
                .isEqualTo("내일 12월 20일 (일) 오후 2:00에 " + subject + " 있어요.");
    }

    @Test
    void 과정형의_전날_안내는_그_회차의_일시와_번호다() {
        Instant second = Instant.parse("2027-01-01T00:05:00Z");
        NotificationMessage message = NotificationMessage.sessionReminder(COURSE, 2, second, "주소", NOW);
        assertThat(message.message()).isEqualTo("내일 2027년 1월 1일 (금) 오전 9:05에 4주 도자기 정규반 2회차가 있어요.");
        assertThat(message.dedupeKey()).isEqualTo("SESSION_REMINDER:7:2");
    }

    @ParameterizedTest
    @CsvSource({"2026-12-19T15:00:00Z,12월 20일 (일) 오전 12:00", "2026-12-20T03:00:00Z,12월 20일 (일) 오후 12:00",
            "2026-12-31T14:59:00Z,12월 31일 (목) 오후 11:59", "2026-12-31T15:00:00Z,2027년 1월 1일 (금) 오전 12:00"})
    void 손님의_일시는_한국_시각이고_올해가_아니면_연도를_붙인다(Instant start, String expected) {
        assertThat(NotificationMessage.bookingConfirmed(booking("체험", start, 1), NOW).message())
                .isEqualTo("체험 " + expected + " 예약이 확정됐어요.");
    }

    @Test
    void 처리_기한_임박은_예약마다_하나다() {
        assertThat(NotificationMessage.bookingDueSoon(SINGLE, DUE).dedupeKey()).isEqualTo("BOOKING_DUE_SOON:7");
    }

    // 009 research R1: 가장 긴 제목(60자)과 사유(500자), 가장 먼 일시로도 열을 넘지 않음
    @Test
    void 가장_긴_내용도_열의_길이를_넘지_않는다() {
        BookingInfo longest = new BookingInfo(Long.MAX_VALUE, "G-261220-0001", "가".repeat(60),
                Instant.parse("2099-12-20T03:59:00Z"), 100);
        String reason = "가".repeat(500);
        // 도로명주소 200자, 상세 주소 100자와 사이의 빈칸
        String address = "가".repeat(301);
        Instant dueAt = longest.firstStartAt();
        List<Function<BookingInfo, NotificationMessage>> all = List.of(
                b -> NotificationMessage.bookingConfirmed(b, NOW), b -> NotificationMessage.bookingRejected(b, reason),
                NotificationMessage::bookingExpired, b -> NotificationMessage.bookingCancelledByHost(b, reason),
                b -> NotificationMessage.scheduleCancelled(b, reason, NOW),
                b -> NotificationMessage.sessionReminder(b, 100, dueAt, address, NOW),
                NotificationMessage::noShowMarked, NotificationMessage::noShowWithdrawn,
                b -> NotificationMessage.bookingRequested(b, Integer.MAX_VALUE, dueAt),
                b -> NotificationMessage.bookingAutoConfirmed(b, Integer.MAX_VALUE),
                b -> NotificationMessage.bookingCancelledByGuest(b, reason),
                b -> NotificationMessage.bookingPeopleReduced(b, Integer.MAX_VALUE, Integer.MAX_VALUE),
                b -> NotificationMessage.bookingDueSoon(b, dueAt));
        assertThat(all.stream().map(create -> create.apply(longest))).allSatisfy(message -> {
            assertThat(message.message()).hasSizeLessThanOrEqualTo(300);
            assertThat(message.targetPath()).hasSizeLessThanOrEqualTo(200);
            assertThat(message.detail() == null ? "" : message.detail()).hasSizeLessThanOrEqualTo(500);
            assertThat(message.dedupeKey() == null ? "" : message.dedupeKey()).hasSizeLessThanOrEqualTo(60);
        });
        assertThat(Stream.of(NotificationKind.values()).map(Enum::name)).allMatch(name -> name.length() <= 30);
    }
}
