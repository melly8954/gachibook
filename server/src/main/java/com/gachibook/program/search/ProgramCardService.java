package com.gachibook.program.search;

import static com.gachibook.category.QCategory.category;
import static com.gachibook.host.profile.QHost.host;
import static com.gachibook.image.QStoredImage.storedImage;
import static com.gachibook.program.QProgram.program;
import static com.gachibook.program.schedule.QProgramSchedule.programSchedule;

import com.gachibook.booking.core.BookingSeats;
import com.gachibook.category.Category;
import com.gachibook.category.PublicCategoryList.PublicCategory;
import com.gachibook.image.ImageFiles;
import com.gachibook.image.ImageSize;
import com.gachibook.program.GuestVisibility;
import com.gachibook.program.Program;
import com.gachibook.program.ProgramContent;
import com.gachibook.program.QProgramImage;
import com.gachibook.program.search.ProgramCard.CardSchedule;
import com.gachibook.program.search.ScheduleView.Status;
import com.querydsl.core.Tuple;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 고른 프로그램의 카드 만들기 (007 research R2) */
@Service
@Transactional(readOnly = true)
public class ProgramCardService {

    private static final QProgramImage cover = new QProgramImage("cover");

    private record Upcoming(Instant firstStartAt, ScheduleView view) {
    }

    private final JPAQueryFactory queries;
    private final BookingSeats seats;
    private final ImageFiles files;

    public ProgramCardService(EntityManager entityManager, BookingSeats seats, ImageFiles files) {
        this.queries = new JPAQueryFactory(entityManager);
        this.seats = seats;
        this.files = files;
    }

    /**
     * 받은 순서대로 만든 카드
     *
     * @param ids 겹치지 않는 프로그램 번호. 손님에게 보이지 않는 프로그램은 결과에서 빠진다
     */
    public List<ProgramCard> getCards(List<Long> ids, Instant now) {
        return getCards(ids, SchedulePeriod.ALL, now);
    }

    /** 그 기간의 일정만 본 카드 */
    List<ProgramCard> getCards(List<Long> ids, SchedulePeriod period, Instant now) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Tuple> rows = queries.select(program, host.info.activityName, category, storedImage).from(program)
                .join(host).on(host.memberId.eq(program.hostMemberId))
                .join(category).on(category.id.eq(program.content.categoryId))
                .join(program.images, cover).on(cover.position.eq(0))
                .join(storedImage).on(storedImage.id.eq(cover.imageId))
                .where(program.id.in(ids), GuestVisibility.exceptSchedule())
                .fetch().stream()
                .collect(Collectors.toMap(row -> row.get(program).getId(), Function.identity()));
        Map<Long, List<Upcoming>> schedules = upcomingOf(ids, period, now);
        return ids.stream().filter(id -> rows.containsKey(id) && schedules.containsKey(id))
                .map(id -> cardOf(rows.get(id), schedules.get(id))).toList();
    }

    // 프로그램마다 가까운 순
    private Map<Long, List<Upcoming>> upcomingOf(List<Long> ids, SchedulePeriod period, Instant now) {
        List<Tuple> rows = queries.select(program.id, program.content.bookingCloseHours, programSchedule.id,
                        programSchedule.firstStartAt, programSchedule.capacity)
                .from(program)
                .join(programSchedule).on(GuestVisibility.isUpcoming(now).and(ProgramSearchQuery.isIn(period)))
                .where(program.id.in(ids))
                .orderBy(programSchedule.firstStartAt.asc(), programSchedule.id.asc())
                .fetch();
        Map<Long, Integer> taken = seats.getTaken(rows.stream().map(row -> row.get(programSchedule.id)).toList());
        return rows.stream()
                .collect(Collectors.groupingBy(row -> Objects.requireNonNull(row.get(program.id)),
                        Collectors.mapping(row -> toUpcoming(row, taken, now), Collectors.toList())));
    }

    private static Upcoming toUpcoming(Tuple row, Map<Long, Integer> taken, Instant now) {
        Instant firstStartAt = row.get(programSchedule.firstStartAt);
        int capacity = row.get(programSchedule.capacity);
        return new Upcoming(firstStartAt, ScheduleView.of(firstStartAt, row.get(program.content.bookingCloseHours),
                capacity, RemainingSeats.of(capacity, taken.getOrDefault(row.get(programSchedule.id), 0)), now));
    }

    private ProgramCard cardOf(Tuple row, List<Upcoming> upcoming) {
        Program found = row.get(program);
        ProgramContent content = found.getContent();
        Category used = row.get(category);
        List<Upcoming> open = upcoming.stream().filter(one -> one.view().status() == Status.OPEN).toList();
        List<Upcoming> shown = open.isEmpty() ? upcoming : open;
        Upcoming nearest = shown.getFirst();
        return new ProgramCard(found.getId(), content.getTitle(), row.get(host.info.activityName),
                files.find(row.get(storedImage), ImageSize.SMALL).url(),
                new PublicCategory(used.getId(), used.getName(), used.getIcon()), found.getPlace().getRegionName(),
                content.getLevel(), content.getDurationMinutes(), content.getPrice(),
                new CardSchedule(nearest.firstStartAt(), nearest.view().status(), nearest.view().remainingSeats()),
                shown.size() - 1, nearest.view().badges());
    }
}
