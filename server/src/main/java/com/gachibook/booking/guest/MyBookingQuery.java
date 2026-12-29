package com.gachibook.booking.guest;

import static com.gachibook.booking.core.QBooking.booking;
import static com.gachibook.image.QStoredImage.storedImage;
import static com.gachibook.program.QProgram.program;
import static com.gachibook.program.schedule.QProgramSchedule.programSchedule;

import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingDetailReader;
import com.gachibook.booking.core.BookingRepository;
import com.gachibook.booking.core.BookingStatus;
import com.gachibook.booking.guest.MyBookingDetail.Announcement;
import com.gachibook.booking.guest.MyBookingDetail.BookedHost;
import com.gachibook.common.paging.CursorResponse;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.HostInfo;
import com.gachibook.host.profile.HostRepository;
import com.gachibook.image.UploadedImage;
import com.gachibook.image.UploadedImages;
import com.gachibook.notification.announcement.ScheduleAnnouncementRepository;
import com.gachibook.program.Program;
import com.gachibook.program.ProgramRepository;
import com.gachibook.program.QProgramImage;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.program.schedule.ProgramScheduleRepository;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.DateTimePath;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 손님의 예약 조회 (008 FR-011, C-05, C-06) */
@Repository
@Transactional(readOnly = true)
public class MyBookingQuery {

    private static final int PAGE_SIZE = 10;
    private static final QProgramImage cover = new QProgramImage("cover");

    /** 목록의 탭. 탭마다 정렬이 정해져 있다 (008 research R12) */
    public enum Tab {
        UPCOMING(BookingStatus.ACTIVE, programSchedule.firstStartAt, true),
        PAST(Set.of(BookingStatus.COMPLETED, BookingStatus.NO_SHOW), programSchedule.lastStartAt, false),
        CLOSED(Set.of(BookingStatus.REJECTED, BookingStatus.CANCELLED_BY_GUEST, BookingStatus.CANCELLED_BY_HOST),
                booking.lastChangedAt, false);

        private final Set<BookingStatus> statuses;
        private final DateTimePath<Instant> sortedBy;
        private final boolean ascending;

        Tab(Set<BookingStatus> statuses, DateTimePath<Instant> sortedBy, boolean ascending) {
            this.statuses = statuses;
            this.sortedBy = sortedBy;
            this.ascending = ascending;
        }

        private BooleanExpression after(BookingCursor cursor) {
            Instant time = cursor.time();
            BooleanExpression sameTime = sortedBy.eq(time);
            return ascending ? sortedBy.gt(time).or(sameTime.and(booking.id.gt(cursor.id())))
                    : sortedBy.lt(time).or(sameTime.and(booking.id.lt(cursor.id())));
        }
    }

    private final JPAQueryFactory queries;
    private final BookingRepository bookings;
    private final ProgramScheduleRepository schedules;
    private final ProgramRepository programs;
    private final HostRepository hosts;
    private final UploadedImages profileImages;
    private final BookingDetailReader details;
    private final ScheduleAnnouncementRepository announcements;
    private final Clock clock;

    public MyBookingQuery(EntityManager entityManager, BookingRepository bookings,
            ProgramScheduleRepository schedules, ProgramRepository programs, HostRepository hosts,
            UploadedImages profileImages, BookingDetailReader details,
            ScheduleAnnouncementRepository announcements, Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.bookings = bookings;
        this.schedules = schedules;
        this.programs = programs;
        this.hosts = hosts;
        this.profileImages = profileImages;
        this.details = details;
        this.announcements = announcements;
        this.clock = clock;
    }

    /**
     * 내 예약의 한 쪽. 전체 수는 첫 쪽에만 담는다
     *
     * @param encodedCursor 첫 쪽이면 null
     */
    public CursorResponse<MyBookingItem> find(long memberId, Tab tab, String encodedCursor) {
        BookingCursor cursor = encodedCursor == null ? null : BookingCursor.decode(encodedCursor, tab);
        BooleanExpression mine = booking.memberId.eq(memberId).and(booking.status.in(tab.statuses));
        NumberExpression<Integer> sessionCount = programSchedule.sessions.size();
        List<Tuple> rows = queries.select(booking, program, programSchedule, storedImage, sessionCount)
                .from(booking)
                .join(programSchedule).on(programSchedule.id.eq(booking.scheduleId))
                .join(program).on(program.id.eq(programSchedule.programId))
                .leftJoin(program.images, cover).on(cover.position.eq(0))
                .leftJoin(storedImage).on(storedImage.id.eq(cover.imageId))
                .where(mine, cursor == null ? null : tab.after(cursor))
                .orderBy(tab.ascending ? tab.sortedBy.asc() : tab.sortedBy.desc(),
                        tab.ascending ? booking.id.asc() : booking.id.desc())
                // 하나 더 읽어 다음 쪽이 있는지 확인
                .limit(PAGE_SIZE + 1L).fetch();
        List<Tuple> page = rows.subList(0, Math.min(PAGE_SIZE, rows.size()));
        String next = rows.size() > PAGE_SIZE ? cursorOf(tab, page.getLast()).encode() : null;
        List<MyBookingItem> items = page.stream().map(row -> {
            Booking found = row.get(booking);
            Program booked = row.get(program);
            return new MyBookingItem(found.getId(), found.getBookingNumber(), found.getStatus(),
                    booked.getContent().getTitle(), details.coverUrlOf(row.get(storedImage)), booked.isDeleted(),
                    row.get(programSchedule).getFirstStartAt(), row.get(sessionCount), found.getPeople());
        }).toList();
        if (cursor != null) {
            return CursorResponse.next(items, next);
        }
        Long total = queries.select(booking.count()).from(booking).where(mine).fetchOne();
        return CursorResponse.first(items, next, total == null ? 0 : total);
    }

    private static BookingCursor cursorOf(Tab tab, Tuple last) {
        Booking found = last.get(booking);
        ProgramSchedule schedule = last.get(programSchedule);
        Instant time = switch (tab) {
            case UPCOMING -> schedule.getFirstStartAt();
            case PAST -> schedule.getLastStartAt();
            case CLOSED -> found.getLastChangedAt();
        };
        return BookingCursor.of(tab, time, found.getId());
    }

    /** 내 예약의 상세. 남의 예약은 없는 것과 같다 (001 FR-016) */
    public MyBookingDetail get(long memberId, long id) {
        Booking found = bookings.findByIdAndMemberId(id, memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        ProgramSchedule schedule = schedules.findById(found.getScheduleId()).orElseThrow();
        Program booked = programs.findById(schedule.getProgramId()).orElseThrow();
        return MyBookingDetail.of(found, booked, schedule, details.findCoverUrl(booked), details.findReason(found),
                hostOf(found, booked), announcementsFor(found), clock.instant());
    }

    // 009 research R12: 예약하기 전에 보낸 것도 보이고, 취소·거절된 예약에는 그 전에 보낸 것만 보임
    private List<Announcement> announcementsFor(Booking found) {
        boolean closed = Tab.CLOSED.statuses.contains(found.getStatus());
        return announcements.findByScheduleIdOrderByIdDesc(found.getScheduleId()).stream()
                .filter(sent -> sent.getContent() != null)
                .filter(sent -> !closed || sent.getCreatedAt().isBefore(found.getLastChangedAt()))
                .map(sent -> new Announcement(sent.getId(), sent.getContent(), sent.getCreatedAt())).toList();
    }

    // 005 FR-005: 호스트의 연락처는 확정된 손님에게만 보임
    private BookedHost hostOf(Booking found, Program booked) {
        return hosts.findByMemberId(booked.getHostMemberId()).map(host -> {
            HostInfo info = host.getInfo();
            UploadedImage photo = profileImages.find(host.getProfileImageId());
            return new BookedHost(host.getId(), info.getActivityName(), info.getIntro(),
                    photo == null ? null : photo.url(), host.getActiveSince().toString(),
                    host.getSpaceImageIds().stream().map(id -> profileImages.find(id).url()).toList(),
                    found.getStatus() == BookingStatus.CONFIRMED ? info.getPhone() : null);
        }).orElse(null);
    }
}
