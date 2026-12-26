package com.gachibook.booking.core;

import static com.gachibook.booking.core.BookingStatus.CANCELLED_BY_GUEST;
import static com.gachibook.booking.core.BookingStatus.CANCELLED_BY_HOST;
import static com.gachibook.booking.core.BookingStatus.COMPLETED;
import static com.gachibook.booking.core.BookingStatus.CONFIRMED;
import static com.gachibook.booking.core.BookingStatus.NO_SHOW;
import static com.gachibook.booking.core.BookingStatus.REJECTED;
import static com.gachibook.booking.core.BookingStatus.REQUESTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.program.ConfirmMode;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.util.ReflectionTestUtils;

/** 상태마다 모든 처리를 시도한 결과 (008 FR-007, SC-003, data-model 2장) */
class BookingTransitionTest {

    private static final Instant REQUESTED_AT = Instant.parse("2027-01-05T03:00:00Z");
    private static final Instant FIRST = REQUESTED_AT.plus(Duration.ofDays(10));
    private static final Instant LAST = FIRST.plus(Duration.ofDays(7));
    private static final BookingDeadlines DEADLINES = new BookingDeadlines(FIRST, LAST);
    private static final Instant REJECT_DUE = REQUESTED_AT.plus(Duration.ofHours(48));
    private static final Instant GUEST_CANCEL_DUE = FIRST.minus(Duration.ofHours(24));
    private static final Instant NO_SHOW_DUE = LAST.plus(Duration.ofHours(72));
    // 노쇼로 바꾼 시각은 신청 시각과 같게 둠
    private static final Instant WITHDRAW_DUE = REQUESTED_AT.plus(Duration.ofDays(7));

    private enum Action {
        CONFIRM, REJECT, GUEST_CANCEL, HOST_CANCEL, REDUCE, EXPIRE, COMPLETE, MARK_NO_SHOW, WITHDRAW_NO_SHOW;

        BookingHistory run(Booking booking, Instant now) {
            return switch (this) {
                case CONFIRM -> booking.confirm(now);
                case REJECT -> booking.reject("사정", now);
                case GUEST_CANCEL -> booking.cancelByGuest(BookingReason.PERSONAL, null, DEADLINES, now);
                case HOST_CANCEL -> booking.cancelByHost("사정", DEADLINES, now);
                case REDUCE -> booking.reducePeople(2, 0, DEADLINES, now);
                case EXPIRE -> booking.expire(now);
                case COMPLETE -> booking.complete(DEADLINES, now);
                case MARK_NO_SHOW -> booking.markNoShow(DEADLINES, now);
                case WITHDRAW_NO_SHOW -> booking.withdrawNoShow(now);
            };
        }
    }

    /** @param dueAt 이 시각부터 할 수 없다. 자동 처리는 이 시각부터 할 수 있다 */
    private record Allowed(BookingStatus next, BookingActor actor, Instant dueAt) {
    }

    private static final Map<BookingStatus, Map<Action, Allowed>> ALLOWED = Map.of(
            REQUESTED, Map.of(
                    Action.CONFIRM, new Allowed(CONFIRMED, BookingActor.HOST, REJECT_DUE),
                    Action.REJECT, new Allowed(REJECTED, BookingActor.HOST, REJECT_DUE),
                    Action.GUEST_CANCEL, new Allowed(CANCELLED_BY_GUEST, BookingActor.GUEST, REJECT_DUE),
                    Action.HOST_CANCEL, new Allowed(CANCELLED_BY_HOST, BookingActor.HOST, REJECT_DUE),
                    Action.REDUCE, new Allowed(REQUESTED, BookingActor.GUEST, REJECT_DUE),
                    Action.EXPIRE, new Allowed(REJECTED, BookingActor.SYSTEM, REJECT_DUE)),
            CONFIRMED, Map.of(
                    Action.GUEST_CANCEL, new Allowed(CANCELLED_BY_GUEST, BookingActor.GUEST, GUEST_CANCEL_DUE),
                    Action.HOST_CANCEL, new Allowed(CANCELLED_BY_HOST, BookingActor.HOST, FIRST),
                    Action.REDUCE, new Allowed(CONFIRMED, BookingActor.GUEST, GUEST_CANCEL_DUE),
                    Action.COMPLETE, new Allowed(COMPLETED, BookingActor.SYSTEM, LAST)),
            COMPLETED, Map.of(Action.MARK_NO_SHOW, new Allowed(NO_SHOW, BookingActor.HOST, NO_SHOW_DUE)),
            NO_SHOW, Map.of(Action.WITHDRAW_NO_SHOW, new Allowed(COMPLETED, BookingActor.HOST, WITHDRAW_DUE)));

    private static Stream<Arguments> everything() {
        return Stream.of(BookingStatus.values())
                .flatMap(status -> Stream.of(Action.values()).map(action -> Arguments.of(status, action)));
    }

    @ParameterizedTest
    @MethodSource("everything")
    void 표에_있는_전이만_된다(BookingStatus status, Action action) {
        Allowed allowed = ALLOWED.getOrDefault(status, Map.of()).get(action);
        Booking booking = booking(status);
        if (allowed == null) {
            BusinessException e = catchThrowableOfType(BusinessException.class,
                    () -> action.run(booking, REQUESTED_AT));
            assertThat(e.code()).isEqualTo(ErrorCode.ALREADY_PROCESSED);
            assertThat(e.details()).isEqualTo(Map.of("currentStatus", status.name()));
            expectUnchanged(booking, status);
            return;
        }
        boolean automatic = allowed.actor() == BookingActor.SYSTEM;
        Instant now = automatic ? allowed.dueAt() : allowed.dueAt().minusNanos(1000);
        Instant refusedAt = automatic ? allowed.dueAt().minusNanos(1000) : allowed.dueAt();

        if (automatic) {
            assertThat(catchThrowableOfType(IllegalStateException.class, () -> action.run(booking, refusedAt)))
                    .isNotNull();
        } else {
            BusinessException e = catchThrowableOfType(BusinessException.class, () -> action.run(booking, refusedAt));
            assertThat(e.code()).isEqualTo(ErrorCode.BOOKING_DEADLINE_PASSED);
            assertThat(e.details()).isEqualTo(Map.of("dueAt", allowed.dueAt()));
        }
        expectUnchanged(booking, status);

        BookingHistory history = action.run(booking, now);
        assertThat(booking.getStatus()).isEqualTo(allowed.next());
        assertThat(booking.getLastChangedAt()).isEqualTo(now);
        assertThat(history.getStatus()).isEqualTo(allowed.next());
        assertThat(history.getActor()).isEqualTo(allowed.actor());
        assertThat(history.getKind())
                .isEqualTo(action == Action.REDUCE ? BookingHistory.Kind.PEOPLE : BookingHistory.Kind.STATUS);
        assertThat(history.getPeople()).isEqualTo(action == Action.REDUCE ? 2 : 3);
    }

    @Test
    void 확정_방식에_따라_시작하는_상태가_다르다() {
        Booking auto = new Booking("B-270105-0001", 1, 1, ConfirmMode.AUTO, 3, 1000, DEADLINES, REQUESTED_AT);
        assertThat(auto.getStatus()).isEqualTo(CONFIRMED);
        assertThat(auto.getRejectDueAt()).isNull();
        Booking approval = booking(REQUESTED);
        assertThat(approval.getRejectDueAt()).isEqualTo(REJECT_DUE);
        assertThat(approval.getEstimatedAmount()).isEqualTo(3000);
    }

    // 곱이 int를 넘어도 맞아야 함
    @Test
    void 줄인_금액은_신청_당시_가격으로_계산한다() {
        Booking booking = new Booking("B-270105-0001", 1, 1, ConfirmMode.AUTO, 3, 2_000_000_000, DEADLINES,
                REQUESTED_AT);
        ReflectionTestUtils.setField(booking, "id", 1L);
        booking.reducePeople(2, 0, DEADLINES, REQUESTED_AT);
        assertThat(booking.getEstimatedAmount()).isEqualTo(4_000_000_000L);
        assertThat(booking.getInitialPeople()).isEqualTo(3);
    }

    private static Booking booking(BookingStatus status) {
        Booking booking = new Booking("B-270105-0001", 1, 1, ConfirmMode.APPROVAL, 3, 1000, DEADLINES, REQUESTED_AT);
        ReflectionTestUtils.setField(booking, "id", 1L);
        ReflectionTestUtils.setField(booking, "status", status);
        return booking;
    }

    private static void expectUnchanged(Booking booking, BookingStatus status) {
        assertThat(booking.getStatus()).isEqualTo(status);
        assertThat(booking.getPeople()).isEqualTo(3);
        assertThat(booking.getEstimatedAmount()).isEqualTo(3000);
        assertThat(booking.getLastChangedAt()).isEqualTo(REQUESTED_AT);
    }
}
