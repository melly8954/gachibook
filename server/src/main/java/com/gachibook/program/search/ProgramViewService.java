package com.gachibook.program.search;

import static com.gachibook.program.QProgram.program;
import static com.gachibook.program.schedule.QProgramSchedule.programSchedule;

import com.gachibook.booking.core.BookingSeats;
import com.gachibook.category.Category;
import com.gachibook.category.CategoryRepository;
import com.gachibook.category.PublicCategoryList.PublicCategory;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.time.ClockConfig;
import com.gachibook.host.profile.Host;
import com.gachibook.host.profile.HostRepository;
import com.gachibook.image.ImageFiles;
import com.gachibook.image.ImageFiles.SizedImage;
import com.gachibook.image.ImageSize;
import com.gachibook.image.StoredImage;
import com.gachibook.image.StoredImageRepository;
import com.gachibook.image.UploadedImage;
import com.gachibook.image.UploadedImages;
import com.gachibook.program.GuestVisibility;
import com.gachibook.program.Program;
import com.gachibook.program.ProgramContent;
import com.gachibook.program.ProgramRepository;
import com.gachibook.program.schedule.ProgramSchedule;
import com.gachibook.program.schedule.ProgramScheduleRepository;
import com.gachibook.program.search.ProgramView.GuestHost;
import com.gachibook.program.search.ProgramView.Photo;
import com.gachibook.program.search.ProgramView.Place;
import com.gachibook.program.search.ProgramView.UpcomingSchedule;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 손님의 프로그램 상세 조회 (007 C-03, research R5, R6) */
@Service
@Transactional(readOnly = true)
public class ProgramViewService {

    /** 볼 수 없는 프로그램 대신 보일 곳. 카테고리도 볼 수 없으면 null */
    public record Unavailable(Long categoryId) {
    }

    private final JPAQueryFactory queries;
    private final ProgramRepository programs;
    private final ProgramScheduleRepository schedules;
    private final BookingSeats seats;
    private final CategoryRepository categories;
    private final HostRepository hosts;
    private final StoredImageRepository images;
    private final UploadedImages profileImages;
    private final ImageFiles files;
    private final Clock clock;

    public ProgramViewService(EntityManager entityManager, ProgramRepository programs,
            ProgramScheduleRepository schedules, BookingSeats seats, CategoryRepository categories,
            HostRepository hosts, StoredImageRepository images, UploadedImages profileImages, ImageFiles files,
            Clock clock) {
        this.queries = new JPAQueryFactory(entityManager);
        this.programs = programs;
        this.schedules = schedules;
        this.seats = seats;
        this.categories = categories;
        this.hosts = hosts;
        this.images = images;
        this.profileImages = profileImages;
        this.files = files;
        this.clock = clock;
    }

    /** 공개 프로그램의 상세. 시작 전 일정이 없어도 준다 */
    public ProgramView get(long id) {
        // 공개한 적이 없으면 있다는 것도 알리지 않음 (001 FR-016)
        Program found = programs.findById(id).filter(Program::wasPublished)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        Long categoryId = found.getContent().getCategoryId();
        Category category = categoryId == null ? null : categories.findById(categoryId).orElse(null);
        if (!isVisible(id)) {
            Long suggested = category == null || category.isHidden() ? null : categoryId;
            throw new BusinessException(ErrorCode.PROGRAM_UNAVAILABLE, null, new Unavailable(suggested));
        }
        return viewOf(found, category);
    }

    private boolean isVisible(long id) {
        return queries.selectOne().from(program).where(program.id.eq(id), GuestVisibility.exceptSchedule())
                .fetchFirst() != null;
    }

    private ProgramView viewOf(Program found, Category category) {
        ProgramContent content = found.getContent();
        List<StoredImage> photos = photosOf(found);
        return new ProgramView(found.getId(), content.getTitle(), content.getIntro(),
                photos.stream().map(this::toPhoto).toList(),
                files.find(photos.getFirst(), ImageSize.SMALL).url(),
                new PublicCategory(category.getId(), category.getName(), category.getIcon()), content.getType(),
                content.getLevel(), content.getDurationMinutes(), content.getPrice(), content.getConfirmMode(),
                content.getMaxPartySize(), content.getInclusions(), content.getMaterials(),
                new Place(found.getPlace().getRoadAddress(), content.getDetailAddress(),
                        found.getPlace().getRegionName()),
                hostOf(found.getHostMemberId()), upcomingOf(found));
    }

    private List<StoredImage> photosOf(Program found) {
        Map<Long, StoredImage> byId = images.findAllById(found.getImageIds()).stream()
                .collect(Collectors.toMap(StoredImage::getId, Function.identity()));
        return found.getImageIds().stream().map(byId::get).toList();
    }

    private Photo toPhoto(StoredImage image) {
        SizedImage large = files.find(image, ImageSize.LARGE);
        return new Photo(large.url(), large.width(), large.height());
    }

    private GuestHost hostOf(long memberId) {
        Host host = hosts.findByMemberId(memberId).orElseThrow();
        UploadedImage photo = profileImages.find(host.getProfileImageId());
        return new GuestHost(host.getId(), host.getInfo().getActivityName(), host.getInfo().getIntro(),
                photo == null ? null : photo.url(),
                // 승인일은 다시 입점하면 바뀌므로 행을 만든 때를 씀 (005 data-model 2장)
                YearMonth.from(host.getCreatedAt().atZone(ClockConfig.KST)).toString(),
                host.getSpaceImageIds().stream().map(id -> profileImages.find(id).url()).toList());
    }

    private List<UpcomingSchedule> upcomingOf(Program found) {
        Instant now = clock.instant();
        List<ProgramSchedule> upcoming = queries.select(programSchedule).from(program)
                .join(programSchedule).on(GuestVisibility.isUpcoming(now))
                .where(program.id.eq(found.getId()))
                .orderBy(programSchedule.firstStartAt.asc(), programSchedule.id.asc()).fetch();
        // 일정마다 회차를 조회하지 않게 위에서 읽은 일정의 회차를 한 번에 채움
        List<Long> ids = upcoming.stream().map(ProgramSchedule::getId).toList();
        schedules.findWithSessions(ids);
        Map<Long, Integer> taken = seats.getTaken(ids);
        int closeHours = found.getContent().getBookingCloseHours();
        return upcoming.stream().map(schedule -> {
            int remaining = RemainingSeats.of(schedule.getCapacity(), taken.getOrDefault(schedule.getId(), 0));
            ScheduleView view = ScheduleView.of(schedule.getFirstStartAt(), closeHours, schedule.getCapacity(),
                    remaining, now);
            return new UpcomingSchedule(schedule.getId(), view.status(), remaining, schedule.getStartAts());
        }).toList();
    }
}
