package com.gachibook.image;

import com.gachibook.home.banner.BannerRepository;
import com.gachibook.host.profile.HostRepository;
import com.gachibook.notice.NoticeRepository;
import com.gachibook.program.ProgramRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 바꾸거나 저장하지 않은 프로필·프로그램·공지·배너 사진의 정리 (005 research R9, 006 research R8, 010 research R5) */
@Component
public class ImageCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(ImageCleanupJob.class);

    // 올리고 나서 양식을 저장할 때까지 기다리는 시간
    private static final Duration KEEP = Duration.ofHours(24);

    private final ImageCleanup cleanup;
    private final HostRepository hosts;
    private final ProgramRepository programs;
    private final NoticeRepository notices;
    private final BannerRepository banners;
    private final Clock clock;

    public ImageCleanupJob(ImageCleanup cleanup, HostRepository hosts, ProgramRepository programs,
            NoticeRepository notices, BannerRepository banners, Clock clock) {
        this.cleanup = cleanup;
        this.hosts = hosts;
        this.programs = programs;
        this.notices = notices;
        this.banners = banners;
        this.clock = clock;
    }

    /** 한 번 정리. 한 장이 실패해도 나머지는 계속하고, 실패한 것은 다음 번에 다시 한다 */
    @Scheduled(cron = "0 5 * * * *")
    @SchedulerLock(name = "image-cleanup", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void run() {
        Instant uploadedBefore = clock.instant().minus(KEEP);
        deleteAll(hosts.findUnusedProfileImageIds(uploadedBefore));
        deleteAll(programs.findUnusedImageIds(uploadedBefore));
        deleteAll(notices.findUnusedImageIds(uploadedBefore));
        deleteAll(banners.findUnusedImageIds(uploadedBefore));
    }

    private void deleteAll(List<Long> imageIds) {
        for (long imageId : imageIds) {
            try {
                cleanup.delete(imageId);
            } catch (RuntimeException e) {
                log.error("사진 {} 삭제 실패", imageId, e);
            }
        }
    }
}
