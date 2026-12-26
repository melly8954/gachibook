package com.gachibook.booking.core;

import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 회원의 개인정보를 지울 때의 예약 처리 (008 data-model 4장, research R10) */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class BookingMemberCleanup {

    private final BookingHistoryRepository histories;

    public BookingMemberCleanup(BookingHistoryRepository histories) {
        this.histories = histories;
    }

    /**
     * 그 회원이 한 예약과 받은 예약의 사유 글을 모두 비우기
     *
     * <p>누가 썼는지는 가리지 않는다. 회원, 프로그램과 일정을 잠근 뒤에 부른다(008 research R2).
     */
    public void eraseReasons(long memberId) {
        // 손님과 호스트를 동시에 지워도 서로 기다리지 않게 번호 순서로 잠금
        List<Long> ids = histories.lockReasonsOf(memberId);
        if (!ids.isEmpty()) {
            histories.eraseReasons(ids);
        }
    }
}
