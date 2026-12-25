package com.gachibook.host.review;

import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.Host;
import com.gachibook.host.profile.HostInfo;
import com.gachibook.host.profile.HostLock;
import com.gachibook.host.profile.HostProfileService;
import com.gachibook.host.profile.HostProfileView;
import com.gachibook.host.profile.HostRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 호스트의 활동명 변경 요청 (005 FR-006, research R3, R4) */
@Service
@Transactional
public class NameChangeService {

    private final HostReviewRepository reviews;
    private final HostRepository hosts;
    private final ActivityNameRegistry names;
    private final HostProfileService profiles;
    private final HostLock lock;
    private final Clock clock;

    public NameChangeService(HostReviewRepository reviews, HostRepository hosts, ActivityNameRegistry names,
            HostProfileService profiles, HostLock lock, Clock clock) {
        this.reviews = reviews;
        this.hosts = hosts;
        this.names = names;
        this.profiles = profiles;
        this.lock = lock;
        this.clock = clock;
    }

    /** 활동명 변경 요청. 심사 중인 요청이 있으면 새 이름으로 바꾼다 */
    public HostProfileView request(long memberId, String activityName) {
        lock.lockActive(memberId);
        String currentName = hosts.findByMemberId(memberId).filter(Host::isWorking)
                .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN)).getInfo().getActivityName();
        HostInfo requested = HostInfo.nameOnly(activityName);
        // 띄어쓰기나 대소문자만 바꾸는 요청은 받으므로 보이는 이름으로 비교
        if (requested.getActivityName().equals(currentName)) {
            throw BusinessException.invalidFields(
                    List.of(new ApiError.FieldError("activityName", "지금 쓰고 있는 활동명이에요.")));
        }

        names.register(memberId, requested.getActivityName());
        Instant now = clock.instant();
        Optional<HostReview> pending = reviews.findPending(memberId);
        if (pending.isPresent()) {
            String replacedName = pending.get().getInfo().getActivityName();
            pending.get().requestAgain(requested, now);
            names.release(memberId, replacedName, currentName, requested.getActivityName());
        } else {
            reviews.save(HostReview.nameChange(memberId, requested, currentName, now));
        }
        return profiles.get(memberId);
    }
}
