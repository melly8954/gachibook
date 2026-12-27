package com.gachibook.notice;

import static com.gachibook.notice.NoticeDisplayStatus.DRAFT;
import static com.gachibook.notice.NoticeDisplayStatus.HIDDEN;
import static com.gachibook.notice.NoticeDisplayStatus.PUBLISHED;
import static com.gachibook.notice.NoticeDisplayStatus.SCHEDULED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.gachibook.common.persistence.AlreadyProcessedException;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** 공지의 상태 전이 (010 research R3, data-model 1장) */
class NoticeStatusTest {

    private static final Instant NOW = Instant.parse("2027-03-10T03:00:00Z");
    private static final Instant BEFORE = NOW.minusSeconds(3600);
    private static final Instant LATER = NOW.plusSeconds(3600);

    private enum Action {
        SAVE_AS_DRAFT(notice -> notice.saveAsDraft(NOW)),
        PUBLISH_NOW(notice -> notice.publish(NOW, NOW)),
        SCHEDULE(notice -> notice.publish(LATER.plusSeconds(1), NOW)),
        HIDE(notice -> notice.hide(NOW)),
        SHOW(notice -> notice.show(NOW)),
        DELETE(notice -> notice.requireUnpublished(NOW));

        private final Consumer<Notice> run;

        Action(Consumer<Notice> run) {
            this.run = run;
        }
    }

    // 여기에 없는 처리는 모두 거절해야 함
    private static final Map<NoticeDisplayStatus, Map<Action, NoticeDisplayStatus>> ALLOWED = Map.of(
            DRAFT, Map.of(Action.SAVE_AS_DRAFT, DRAFT, Action.PUBLISH_NOW, PUBLISHED, Action.SCHEDULE, SCHEDULED,
                    Action.DELETE, DRAFT),
            SCHEDULED, Map.of(Action.SAVE_AS_DRAFT, DRAFT, Action.PUBLISH_NOW, PUBLISHED, Action.SCHEDULE, SCHEDULED,
                    Action.DELETE, SCHEDULED),
            PUBLISHED, Map.of(Action.HIDE, HIDDEN),
            HIDDEN, Map.of(Action.SHOW, PUBLISHED));

    static Stream<Arguments> everyAction() {
        return Stream.of(NoticeDisplayStatus.values())
                .flatMap(from -> Stream.of(Action.values()).map(action -> Arguments.of(from, action)));
    }

    @ParameterizedTest
    @MethodSource("everyAction")
    void 정한_전이만_되고_나머지는_아무것도_바꾸지_않는다(NoticeDisplayStatus from, Action action) {
        Notice notice = noticeIn(from);
        Instant publishAt = notice.getPublishAt();
        NoticeDisplayStatus expected = ALLOWED.get(from).get(action);

        if (expected != null) {
            action.run.accept(notice);
            assertThat(notice.statusAt(NOW)).isEqualTo(expected);
            return;
        }
        AlreadyProcessedException error =
                catchThrowableOfType(AlreadyProcessedException.class, () -> action.run.accept(notice));
        assertThat(error).isNotNull();
        assertThat(error.details()).isEqualTo(Map.of("currentStatus", from.name()));
        assertThat(notice.statusAt(NOW)).isEqualTo(from);
        assertThat(notice.getPublishAt()).isEqualTo(publishAt);
    }

    @Test
    void 게시_시각_정각부터_게시된_것이다() {
        Notice notice = noticeIn(SCHEDULED);

        assertThat(notice.statusAt(LATER.minusNanos(1000))).isEqualTo(SCHEDULED);
        assertThat(notice.statusAt(LATER)).isEqualTo(PUBLISHED);
    }

    @Test
    void 숨겼다_다시_보여도_게시_시각은_그대로다() {
        Notice notice = noticeIn(HIDDEN);

        notice.show(NOW);

        assertThat(notice.getPublishAt()).isEqualTo(BEFORE);
    }

    @Test
    void 작성_중으로_되돌리면_게시_시각이_없다() {
        Notice notice = noticeIn(SCHEDULED);

        notice.saveAsDraft(NOW);

        assertThat(notice.getPublishAt()).isNull();
    }

    private static Notice noticeIn(NoticeDisplayStatus status) {
        Notice notice = new Notice("제목", "본문", NoticeAudience.ALL, false, false, Set.of());
        switch (status) {
            case DRAFT -> { }
            case SCHEDULED -> notice.publish(LATER, NOW);
            case PUBLISHED -> notice.publish(BEFORE, BEFORE);
            case HIDDEN -> {
                notice.publish(BEFORE, BEFORE);
                notice.hide(NOW);
            }
        }
        assertThat(notice.statusAt(NOW)).isEqualTo(status);
        return notice;
    }
}
