package com.gachibook.host.profile;

import java.time.Clock;
import java.time.Duration;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 바꾸거나 저장하지 않은 프로필 사진의 정리 (005 research R9) */
// TODO: PROGRAM 사진의 정리 (specs/006-program-schedule)
@Component
public class ProfileImageCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(ProfileImageCleanupJob.class);

    // 올리고 나서 양식을 저장할 때까지 기다리는 시간
    private static final Duration KEEP = Duration.ofHours(24);

    private final ProfileImageCleanup cleanup;
    private final HostRepository hosts;
    private final Clock clock;

    public ProfileImageCleanupJob(ProfileImageCleanup cleanup, HostRepository hosts, Clock clock) {
        this.cleanup = cleanup;
        this.hosts = hosts;
        this.clock = clock;
    }

    /** 한 번 정리. 한 장이 실패해도 나머지는 계속하고, 실패한 것은 다음 번에 다시 한다 */
    @Scheduled(cron = "0 5 * * * *")
    @SchedulerLock(name = "profile-image-cleanup", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void run() {
        for (long imageId : hosts.findUnusedProfileImageIds(clock.instant().minus(KEEP))) {
            try {
                cleanup.delete(imageId);
            } catch (RuntimeException e) {
                log.error("프로필 사진 {} 삭제 실패", imageId, e);
            }
        }
    }
}
