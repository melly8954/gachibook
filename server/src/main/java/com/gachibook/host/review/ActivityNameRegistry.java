package com.gachibook.host.review;

import com.gachibook.common.persistence.ConstraintViolations;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.host.profile.ActivityName;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 활동명의 등록과 풀기 (005 research R3)
 *
 * <p>이름이 같은지는 모두 비교용 값으로 본다. 이름을 바꿀 때는 새 이름을 먼저 등록하고 옛 이름을 나중에 푼다.
 * 순서가 반대면 두 회원이 서로의 이름으로 동시에 바꿀 때 교착이 난다.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ActivityNameRegistry {

    private final HostNameRepository names;

    public ActivityNameRegistry(HostNameRepository names) {
        this.names = names;
    }

    /** 등록. 이미 자기 것이면 그대로 두고, 다른 회원의 것이면 거절한다 */
    public void register(long memberId, String activityName) {
        String key = ActivityName.keyOf(activityName);
        Optional<HostName> registered = names.findById(key);
        if (registered.isPresent()) {
            if (registered.get().getMemberId() != memberId) {
                throw new BusinessException(ErrorCode.HOST_NAME_TAKEN);
            }
            return;
        }
        try {
            names.saveAndFlush(new HostName(key, memberId));
        } catch (DataIntegrityViolationException e) {
            // 앞의 확인과 저장 사이에 다른 회원이 먼저 등록한 경우
            throw ConstraintViolations.isViolationOf(e, HostName.KEY_UNIQUE)
                    ? new BusinessException(ErrorCode.HOST_NAME_TAKEN) : e;
        }
    }

    /**
     * 더 쓰지 않는 이름 풀기
     *
     * @param kept 계속 쓰는 이름들. 비교용 값이 같은 것이 있으면 풀지 않는다. 없는 이름은 null
     */
    public void release(long memberId, String activityName, String... kept) {
        String key = ActivityName.keyOf(activityName);
        for (String name : kept) {
            if (name != null && key.equals(ActivityName.keyOf(name))) {
                return;
            }
        }
        names.deleteOwned(key, memberId);
    }

    /** 회원의 이름을 모두 풀기 */
    public void releaseAll(long memberId) {
        names.deleteByMemberId(memberId);
    }
}
